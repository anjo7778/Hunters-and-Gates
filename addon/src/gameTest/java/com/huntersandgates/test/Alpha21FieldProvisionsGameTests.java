package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchTrialPreparationRules;
import com.huntersandgates.monarch.MonarchTrialSupplies;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.food.FoodRuntime;
import java.util.Collection;
import java.util.List;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Controlled provisions and a separate counter exchange. Stock and ingredients
 * are fixture inputs. Ordinary item use and the public ledger own settlement. */
@GameTestHolder("huntersgates")
public final class Alpha21FieldProvisionsGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> food() {
        if (!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY)) return List.of();
        return List.of(test(17),test(18),new TestFunction("alpha21_field_repair",
                "huntersgates:alpha21_field_repair","huntersgates:formation_arena",150,4,true,
                Alpha21FieldProvisionsGameTests::repair),new TestFunction("alpha21_field_restock",
                "huntersgates:alpha21_field_restock","huntersgates:food_site",150,4,true,
                Alpha21FieldProvisionsGameTests::restock),new TestFunction("alpha21_field_stamina",
                "huntersgates:alpha21_field_stamina","huntersgates:formation_arena",640,4,true,
                Alpha21FieldProvisionsGameTests::stamina));
    }

    // A controlled Roll slot on the original logged-in Survival body.
    // No stamina writes, animation calls, clock advances or manual regeneration.
    private static void stamina(GameTestHelper h){
        h.setBlock(new net.minecraft.core.BlockPos(1,0,1),net.minecraft.world.level.block.Blocks.STONE);
        var f=connected(h);
        var p=f.player;
        var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
        h.assertTrue(patch!=null&&patch.getMaxStamina()>0&&patch.getStamina()==0,"Original exhausted login");
        patch.toMode(yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.PlayerMode.EPICFIGHT,false);
        var slot=patch.getSkill(yesman.epicfight.skill.SkillSlots.DODGE);
        var roll=yesman.epicfight.registry.entries.EpicFightSkills.ROLL.get();
        h.assertTrue(slot.setSkill(roll,true),"Controlled native Roll slot");
        var args=new net.minecraft.nbt.CompoundTag();
        args.putInt("direction",0);args.putFloat("yRot",0);
        float max=patch.getMaxStamina(),price=roll.getDefaultConsumptionAmount(patch);
        var prior=patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName();
        h.assertTrue(max>=price&&price>0&&patch.getStamina()==0&&!slot.requestCasting(patch,args)
                &&patch.getStamina()==0&&java.util.Objects.equals(prior,patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName()),
                "No free dodge or pose at exhaustion");
        inspect(h,f);
        int start=p.server.getTickCount();
        int[] first={-1},gains={0,0};
        float[] last={0},after={0};
        var replies=new java.util.ArrayList<String>();
        boolean[] finish={false};
        h.onEachTick(()->{
            // Service the actual connected transport between observations.
            // The prior run filled all 128 snapshot slots with older packets.
            // Never drain inside inspect or replay a command or Roll request.
            h.assertTrue(f.ownsNativeConnectionTicking(),"Live native connection during recovery");
            f.acknowledgeNativeKeepAlives();
            if(!replies.isEmpty()){
                var actual=f.pendingPreparationReplies();
                h.assertTrue(actual.size()==2&&actual.getFirst().contains(replies.getFirst())
                        &&actual.getLast().contains(replies.getLast()),
                        "Original ordered private stamina messages after native flush: "+actual+" expected="+replies);
                System.out.println("HG_STAMINA_FLUSH owner="+p.getUUID()+" replies="+actual);
                replies.clear();
                if(finish[0]){f.close();h.succeed();return;}
            }
            f.acknowledgeNativeTeleports();
            int age=p.server.getTickCount()-start;
            if(age>0&&com.huntersandgates.power.PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))
                p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                        p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),true));
            float value=patch.getStamina();
            h.assertTrue(age<600&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()
                    &&patch.getMaxStamina()==max&&value>=last[0]&&value<=max,
                    "Observe native rest on same living player age="+age+" last="+last[0]+" current="+value+" first="+first[0]);
            if(value>last[0])gains[first[0]<0?0:1]++;
            last[0]=value;
            if(age%50==0)System.out.println("HG_STAMINA_SAMPLE age="+age+" stamina="+value+" first="+first[0]+" ground="+p.onGround());
            if(value<max||age<65)return;
            h.assertTrue(f.pendingPreparationReplies().isEmpty(),"No previous preparation reply");
            inspect(h,f,replies);
            h.assertTrue(slot.requestCasting(patch,args)&&patch.getStamina()>=0&&patch.getStamina()<value
                    &&yesman.epicfight.gameasset.Animations.BIPED_ROLL_FORWARD.registryName()
                    .equals(patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName()),
                    "Recovered paid Roll must start the native animation at age="+age+" current="+value+" onGround="+p.onGround());
            last[0]=patch.getStamina();
            inspect(h,f,replies);
            if(first[0]<0){first[0]=age;after[0]=last[0];return;}
            h.assertTrue(age>first[0]&&gains[0]>0&&gains[1]>0,"Two separate native recovery periods");
            System.out.println("HG_STAMINA_REST owner="+p.getUUID()+" max="+max+" price="+price+" first="+first[0]
                    +" after="+after[0]+" second="+age+" end="+last[0]+" gains="+gains[0]+","+gains[1]);
            finish[0]=true;
        });
    }

    private static TestFunction test(int food) {
        String id = "alpha21_field_provisions_" + food;
        return new TestFunction(id, "huntersgates:" + id, "huntersgates:formation_arena", 150, 4,
                true, h -> run(h, food));
    }

    private static TestHunters connected(GameTestHelper h) {
        h.assertTrue(Alpha1Profile.monarchsDevelopment() && Alpha1Profile.newMonarchsWorld(), "Alpha 2 fixture only");
        var f = TestHunters.awakened(h);
        h.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { f.close(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { f.close(); }
            @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo next, GameTestRunner runner) { f.close(); }
        });
        f.observeNativePresences();
        var p = f.player;
        p.setGameMode(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
        p.onUpdateAbilities();
        f.enableNativeConnectionTicking();
        return f;
    }

    // Only the shop, raw ingredients and starting hunger are controlled.
    // The buyer must settle each sale through the ordinary public account.
    private static void restock(GameTestHelper h) {
        h.assertTrue(Alpha1Profile.monarchsDevelopment() && Alpha1Profile.newMonarchsWorld(), "Alpha 2 fixture only");
        var f = connected(h);
        var p = f.player;
        var inv = p.getInventory();
        var inputs = new TrialSupplyInputs(h,p,()->true);
        int selected = inv.selected;
        double gold = f.state().golds;
        boolean credits = WorldCredits.usesCredits(p);
        h.assertTrue(gold==0,"No prior Gold in this controlled buyer");
        h.assertTrue(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()
                && inv.countItem(Items.BREAD)==0 && inv.countItem(Items.BEEF)==0
                && WorldCredits.available(p) && WorldCredits.balance(p)==0, "Empty hands and no public funds");
        inv.setItem(selected,new ItemStack(Items.BEEF,5));
        p.getFoodData().setFoodLevel(17);
        int[] using = {0};
        long[] remaining = {-1};
        try {
            FoodCounterFixture.withVisitor(h, p, (counter, saved, shop) -> {
                p.teleportTo(counter.getX()+.5, counter.getY(), counter.getZ()-.5);
                f.acknowledgeNativeTeleports();
                var economy = saved.economy();
                long initial = economy.business(shop).balance();
                var held = p.getMainHandItem().copyWithCount(1);
                for(int i=1;i<=4;i++){
                    String notice=FoodRuntime.sellHeld(p);
                    h.assertTrue(WorldCredits.balance(p)==5L*i && economy.business(shop).balance()==initial-5L*i
                            && WorldCredits.usesCredits(p)==credits && f.state().golds==(credits?gold:5L*i)
                            && inv.countItem(Items.BEEF)==5-i && economy.business(shop).stock().getOrDefault("minecraft:beef",0)==i,
                            "Actual sale "+i+" failed: "+notice);
                }
                var menu = FoodRuntime.openNearbyMenu(p).orElseThrow();
                var price = menu.rows().stream().filter(x->x.item().equals("minecraft:bread")).findFirst().orElseThrow().price();
                h.assertTrue(menu.business().equals(shop) && menu.wallet()==20 && price>0 && price<=16
                        && ItemStack.matches(held,p.getMainHandItem()) && inputs.fieldDue(0,100)
                        && !MonarchTrialPreparationRules.injured(p.getHealth(),p.getMaxHealth()), "Healthy buyer with an earned quote");
                inputs.tryInput(17);
                remaining[0]=20-price;
                h.assertTrue(inputs.shop().equals("paid:minecraft:bread:"+price) && economy.business(shop).balance()==initial-20+price
                        && economy.business(shop).stock().get("minecraft:bread")==2 && WorldCredits.balance(p)==remaining[0]
                        && inv.countItem(Items.BREAD)==1 && p.getUseItem().is(Items.BREAD)
                        && p.getFoodData().getFoodLevel()==17, "Expected one paid loaf before use, got "+inputs.shop());
                inputs.tryInput(17);
                h.assertTrue(WorldCredits.balance(p)==remaining[0] && economy.business(shop).stock().get("minecraft:bread")==2,
                        "No second sale during native use");
            });
        } catch(Exception failure) {
            throw new IllegalStateException("Physical shop exercise failed",failure);
        }
        int start=p.tickCount;
        h.onEachTick(()->{
            f.acknowledgeNativeTeleports();
            f.acknowledgeNativeKeepAlives();
            int elapsed=p.tickCount-start;
            h.assertTrue(f.ownsNativeConnectionTicking() && p.isAlive() && !p.isCreative()
                    && WorldCredits.available(p) && WorldCredits.usesCredits(p)==credits
                    && WorldCredits.balance(p)==remaining[0] && f.state().golds==(credits?gold:remaining[0]),
                    "Same native wallet throughout use. Credits="+credits+" expected="+remaining[0]
                            +" wallet="+WorldCredits.balance(p)+" gold="+f.state().golds+" elapsed="+elapsed);
            if(!inputs.settled(elapsed)){
                h.assertTrue(p.getUseItem().is(Items.BREAD), "Only the purchased loaf");
                using[0]++;
                return;
            }
            if(elapsed<50)return;
            h.assertTrue(using[0]>=30 && using[0]<=40 && p.getFoodData().getFoodLevel()==20
                    && inv.countItem(Items.BREAD)==0 && inv.selected==selected && p.getMainHandItem().is(Items.BEEF)
                    && inv.countItem(Items.BEEF)==1 && p.inventoryMenu.getCarried().isEmpty()
                    && !inputs.fieldDue(elapsed,100), "Paid loaf consumed and original hand restored");
            System.out.println("HG_RESTOCK owner="+p.getUUID()+" sales=4 earned=20 "+inputs.shop()
                    +" wallet="+remaining[0]+" ticks="+using[0]+" food=20 restored=true"
                    +" credits="+credits+" gold="+f.state().golds);
            f.close();
            h.succeed();
        });
    }

    private static String inspect(GameTestHelper h,TestHunters f){
        return inspect(h,f,null);
    }
    private static String inspect(GameTestHelper h,TestHunters f,List<String> deferred){
        var p=f.player;
        var chest=p.getItemBySlot(EquipmentSlot.CHEST).copy();
        var combat=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
        h.assertTrue(combat!=null&&combat.getMaxStamina()>0,"Native Epic Fight owner for preparation");
        float stamina=combat.getStamina(),maximum=combat.getMaxStamina();
        double mana=net.solocraft.api.HunterMana.current(p);
        int xp=p.experienceLevel;
        var feedback=f.observeNativeCastFeedback(()->{
            try{
                return p.server.getCommands().getDispatcher().execute("huntermonarch prepare",
                        p.createCommandSourceStack().withPermission(0))==1;
            }catch(com.mojang.brigadier.exceptions.CommandSyntaxException e){throw new AssertionError(e);}
        });
        String expected=String.format(java.util.Locale.ROOT,"Stamina %.1f/%.1f.",stamina,maximum);
        h.assertTrue(feedback.nativeReturned()&&!feedback.truncated()
                &&combat.getStamina()==stamina&&combat.getMaxStamina()==maximum
                &&net.solocraft.api.HunterMana.current(p)==mana
                &&xp==p.experienceLevel&&ItemStack.matches(chest,p.getItemBySlot(EquipmentSlot.CHEST)),
                "Private read-only preparation message at player permission: "+feedback);
        System.out.println("HG_PREPARE_NATIVE owner="+p.getUUID()+" stamina="+stamina+" maximum="+maximum+" mana="+mana);
        if(deferred!=null){
            // Active connections bundle these until the end of this server tick.
            // Require both actual packets next tick even if a send was immediate.
            deferred.add(expected);
            return null;
        }
        h.assertTrue(feedback.messages().size()==1&&feedback.messages().getFirst().startsWith("chat: Preparation: HP ")
                &&feedback.messages().getFirst().contains(expected),"Private immediate reply: "+feedback);
        return feedback.messages().getFirst();
    }

    // Controlled armor, ingot and vanilla experience. The menu consumes
    // the live items. Never manufacture the output or write Hunter XP.
    private static void repair(GameTestHelper h){
        var f=connected(h);
        var p=f.player;
        var inv=p.getInventory();
        var local=new net.minecraft.core.BlockPos(3,2,3);
        h.setBlock(local.below(),net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(local,net.minecraft.world.level.block.Blocks.ANVIL);
        var pos=h.absolutePos(local);
        p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1.5);
        int selected=inv.selected;
        int ingot=(selected+1)%9;
        var slot=EquipmentSlot.CHEST;
        h.assertTrue(p.experienceLevel==0&&p.getItemBySlot(slot).isEmpty()
                &&inv.getItem(selected).isEmpty()&&inv.getItem(ingot).isEmpty(),"Fresh empty test slots");
        var chest=new ItemStack(Items.IRON_CHESTPLATE);
        int max=chest.getMaxDamage();
        chest.setDamageValue(max-1);
        chest.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Field coat"));
        p.setItemSlot(slot,chest);
        inv.setItem(ingot,new ItemStack(Items.IRON_INGOT));
        h.assertTrue(inspect(h,f).contains("chest durability 1/"+max),"Warn on worn armor");
        var menu=new net.minecraft.world.inventory.AnvilMenu(1,inv,
                net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(),pos));
        var swap=net.minecraft.world.inventory.ClickType.SWAP;
        p.inventoryMenu.clicked(6,selected,swap,p);
        menu.clicked(0,selected,swap,p);
        menu.setItemName("Field coat");
        menu.clicked(1,ingot,swap,p);
        var preview=menu.getSlot(2).getItem().copy();
        var pick=net.minecraft.world.inventory.ClickType.PICKUP;
        int cost=menu.getCost();
        h.assertTrue(menu.stillValid(p)&&!preview.isEmpty()&&cost>0&&preview.getDamageValue()==max-1-max/4
                &&preview.getHoverName().getString().equals("Field coat"),"Exact one-ingot repair preview");
        menu.clicked(2,0,pick,p);
        h.assertTrue(menu.getCarried().isEmpty()&&menu.getSlot(0).getItem().getDamageValue()==max-1
                &&menu.getSlot(1).getItem().is(Items.IRON_INGOT)&&inv.getItem(ingot).isEmpty()
                &&p.experienceLevel==0,"No pickup or material loss without vanilla XP");
        p.giveExperienceLevels(cost);
        menu.clicked(2,0,pick,p);
        h.assertTrue(ItemStack.matches(menu.getCarried(),preview)&&p.experienceLevel==0
                &&menu.getSlot(0).getItem().isEmpty()&&menu.getSlot(1).getItem().isEmpty()
                &&menu.getSlot(2).getItem().isEmpty(),"Pay exactly one ingot and the native level quote");
        menu.clicked(30+selected,0,pick,p);
        p.inventoryMenu.clicked(6,selected,swap,p);
        h.assertTrue(menu.getCarried().isEmpty()&&p.inventoryMenu.getCarried().isEmpty()&&inv.selected==selected
                &&inv.getItem(selected).isEmpty()&&inv.countItem(Items.IRON_INGOT)==0
                &&inv.countItem(Items.IRON_CHESTPLATE)==1&&ItemStack.matches(p.getItemBySlot(slot),preview)
                &&!inspect(h,f).contains("chest durability"),"Re-equip unique repair and clear worn warning");
        System.out.println("HG_FIELD_REPAIR owner="+p.getUUID()+" before=1 after="+(max-preview.getDamageValue())
                +" max="+max+" cost="+cost+" denied=true reequipped=true");
        f.close();
        h.succeed();
    }

    private static void run(GameTestHelper h, int food) {
        var f = connected(h);
        var p = f.player;
        var inv = p.getInventory();
        int selected = inv.selected;
        int bread = (selected+1)%9, medicine = (selected+2)%9;
        var held = p.getMainHandItem().copy();
        h.assertTrue(inv.getItem(bread).isEmpty() && inv.getItem(medicine).isEmpty()
                && p.getOffhandItem().isEmpty() && inv.countItem(Items.BREAD)==0, "Fresh comparison inventory");
        var potion = PotionContents.createItemStack(Items.POTION,Potions.HEALING);
        inv.setItem(bread,new ItemStack(Items.BREAD,2));
        inv.setItem(medicine,potion.copy());
        p.getFoodData().setFoodLevel(food);
        h.assertTrue(MonarchTrialSupplies.staple(inv.getItem(bread)) && MonarchTrialSupplies.medicine(potion),
                "Original supplies are both recognized");
        var inputs = new TrialSupplyInputs(h,p,()->true);
        int start = p.tickCount;
        int[] using = {0};
        h.onEachTick(() -> {
            f.acknowledgeNativeTeleports();
            f.acknowledgeNativeKeepAlives();
            int elapsed = p.tickCount-start;
            if (elapsed < 8) return;
            h.assertTrue(f.ownsNativeConnectionTicking() && !p.isCreative() && p.isAlive()
                    && !MonarchTrialPreparationRules.injured(p.getHealth(),p.getMaxHealth())
                    && ItemStack.matches(inv.getItem(medicine),potion), "Healthy player retains the original medicine");
            if (elapsed == 8) {
                h.assertTrue(p.getFoodData().getFoodLevel()==food && !p.isUsingItem(), "Exact starting hunger");
                h.assertTrue(inputs.fieldDue(elapsed,100)==(food<18), "Hunger alone needs an available staple");
                if (inputs.fieldDue(elapsed,100)) inputs.tryInput(food);
                h.assertTrue(p.isUsingItem()==(food<18) && inv.countItem(Items.BREAD)==2, "No instant refill");
            }
            if (!inputs.settled(elapsed)) {
                h.assertTrue(p.getUseItem().is(Items.BREAD) && !inputs.fieldDue(elapsed,100), "One active food use");
                using[0]++;
                return;
            }
            if (elapsed < 50) return;
            h.assertTrue((food<18 ? using[0]>=30 : using[0]==0) && inv.countItem(Items.BREAD)==(food<18?1:2)
                    && p.getFoodData().getFoodLevel()==(food<18?20:18) && inv.selected==selected
                    && ItemStack.matches(p.getMainHandItem(),held) && p.inventoryMenu.getCarried().isEmpty()
                    && inputs.shop().equals("not_needed") && !inputs.fieldDue(elapsed,100),
                    "Native consumption, original hand, no shop, no second serving");
            System.out.println("HG_FIELD_FOOD owner="+p.getUUID()+" initial="+food+" final="+p.getFoodData().getFoodLevel()
                    +" bread="+inv.countItem(Items.BREAD)+" ticks="+using[0]+" medicine=1 restored=true");
            f.close();
            h.succeed();
        });
    }
}

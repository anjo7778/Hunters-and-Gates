package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansSoulController;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.NativeManaPayments;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CooldownManager;

/** Actual original registry, connected player/controller ticks and native capability writes. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeManaIntegrityGameTests {
    private enum Journey { ORDINARY, LIMITS, CHANNELS, TRANSFER }
    private enum Invalidity { NONE, MANA, CAPABILITY, REGISTRATION }
    private static final String ARC = "arc_lightning", DRAIN = "sans_soul_drain", LINK = "sans_soul_marionette", SIPHON = "absorption_2";

    @GameTest(template="formation_arena",batch="huntersgates_native_mana_ordinary",timeoutTicks=240)
    public static void actualNativeQuoteDebitReceiptAndFreePathsKeepTheirOriginalOwners(GameTestHelper helper) { run(helper,Journey.ORDINARY); }
    @GameTest(template="formation_arena",batch="huntersgates_native_mana_limits",timeoutTicks=240)
    public static void numericLimitsRefuseBeforeEffectsAndObservedInvalidityCannotRevive(GameTestHelper helper) { run(helper,Journey.LIMITS); }
    @GameTest(template="formation_arena",batch="huntersgates_native_mana_channels",timeoutTicks=380)
    public static void originalPaidSoulChannelAndRealUpkeepRetainTheirExactPayment(GameTestHelper helper) { run(helper,Journey.CHANNELS); }
    @GameTest(template="formation_arena",batch=PvpBatchFixture.ENABLED_BATCH,timeoutTicks=420)
    public static void actualPaidSiphonKeepsOriginalIeeeTransferAndItsDistinctIntegerPayment(GameTestHelper helper) { run(helper,Journey.TRANSFER); }

    private static void run(GameTestHelper helper,Journey journey) {
        var fixture=new Fixture(helper,journey);
        PvpBatchFixture.observe(helper,journey==Journey.TRANSFER,fixture::close);
        try { fixture.open(); }
        catch(Throwable failure) { fixture.close(); throw propagate(failure); }
        helper.onEachTick(()->{
            if(fixture.closed)return;
            try { fixture.tick(); }
            catch(Throwable failure) {
                try { fixture.save(); } catch(Throwable saved) { failure.addSuppressed(saved); }
                try { fixture.close(); } catch(Throwable closed) { failure.addSuppressed(closed); }
                throw propagate(failure);
            }
        });
    }
    private static RuntimeException propagate(Throwable failure) {
        if(failure instanceof Error error)throw error;
        return failure instanceof RuntimeException runtime?runtime:new IllegalStateException(failure);
    }
    private static boolean bits(double one,double two) { return Double.doubleToRawLongBits(one)==Double.doubleToRawLongBits(two); }
    private static Object read(Object owner,Class<?> declared,String name) throws ReflectiveOperationException {
        var field=declared.getDeclaredField(name);field.setAccessible(true);return field.get(owner);
    }

    private static final class Actor {
        final TestHunters nativeOwner;
        final List<String> notices=new ArrayList<>();
        int actualPosts;
        Actor(TestHunters nativeOwner) { this.nativeOwner=nativeOwner; }
        ServerPlayer player() { return nativeOwner.player; }
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final Journey journey;
        final ServerLevel level;
        final List<Actor> actors=new ArrayList<>();
        final List<Mob> targets=new ArrayList<>();
        final Map<ServerPlayer,Actor> sessions=new IdentityHashMap<>();
        final Map<LivingEntity,CompoundTag> pendingDamage=new IdentityHashMap<>();
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        final Map<Long,Boolean> tickets=new LinkedHashMap<>();
        final List<NativeCastCommits.Subscription> watches=new ArrayList<>();
        final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();
        final ListTag operations=new ListTag(), hits=new ListTag(), sourceTicks=new ListTag(), ownerControls=new ListTag();
        final CompoundTag evidence=new CompoundTag();
        final Observation observer=new Observation(this);
        Path path;
        Vec3 origin;
        boolean registered,closed,completed,invalidationSeen,injected,watchesArmed;
        Invalidity invalidity=Invalidity.NONE;
        int phase,receiptStart,hitStart;
        long phaseTick;
        double channelMana,linkMana,injectedPrior;
        int drainPrice,linkPrice,upkeepPrice;
        SansSoulController source;
        CompoundTag sourceBefore;
        String operation="";
        Fixture(GameTestHelper helper,Journey journey) { this.helper=helper;this.journey=journey;level=helper.getLevel(); }
        Actor actor() { return actors.getFirst(); }
        ServerPlayer player() { return actor().player(); }
        void check(boolean condition,String message) { helper.assertTrue(condition,message); }

        void open() throws Exception {
            origin=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8,2,8)));
            for(int x=-2;x<=2;x++)for(int z=-2;z<=8;z++)for(int y=-1;y<=3;y++) {
                var pos=BlockPos.containing(origin).offset(x,y,z);force(pos);
                blocks.putIfAbsent(pos,level.getBlockState(pos));level.setBlock(pos,y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
            addActor(origin,journey==Journey.CHANNELS?PowerFamily.SANS:journey==Journey.TRANSFER?PowerFamily.fromId("absorption").orElseThrow():PowerFamily.LIGHTNING);
            if(journey==Journey.TRANSFER)addActor(origin.add(0,0,6),PowerFamily.LIGHTNING);
            NeoForge.EVENT_BUS.register(observer);registered=true;
            path=Path.of("native-mana-integrity-proof",journey.name().toLowerCase(java.util.Locale.ROOT)+"-"+player().getUUID()+".nbt");
            Files.createDirectories(path.getParent());
            evidence.putString("controlled_prerequisites","Original existing Level80/Intelligence100 and native family qualifications; no earned XP or newly acquired skill claim. Invalid balances in named negative controls are explicit fixture inputs.");
            evidence.putString("fractional_contract","Original Soul Drain/refund, passive and Siphon transfer IEEE-754 behavior remains unchanged; exact integer paid receipts are independently checked. No exact-real pair conservation or extreme-transfer protection is claimed.");
        }
        void addActor(Vec3 point,PowerFamily family) {
            var hunter=TestHunters.opposing(helper);var actor=new Actor(hunter);actors.add(actor);sessions.put(hunter.player,actor);
            force(BlockPos.containing(point));hunter.observeNativePresences();hunter.player.setGameMode(GameType.SURVIVAL);
            hunter.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(level.registryAccess(),hunter.player.connection.getConnectionType())),hunter.player.connection);
            hunter.player.connection.teleport(point.x,point.y,point.z,0,0);
            hunter.player.setNoGravity(true); // Stationary controlled geometry; no movement or airborne achievement is claimed.
            var state=hunter.state();state.Level=80;state.prevLevel=80;state.Intelligence=100;state.Vitality=100;state.Player=false;state.systemReleased=false;
            PowerProfiles.assignForTest(hunter.player,family);
            var progress=PowerProgression.get(hunter.player).orElseThrow();var old=progress.families().get(family.id());
            var next=progress.progress(family.id(),old.preserveLegacy(PowerMastery.EXPERT,old.legacyAbilities()));
            check(next.equals(progress)||PowerProgression.updatePlayer(hunter.player,progress.revision(),next),"Controlled existing native family mastery is admitted");
            PowerProfiles.ensureAwakening(hunter.player);PowerProfiles.ensureAwakening(hunter.player);
            state.MP=HunterMana.maximum(hunter.player);CooldownManager.set(hunter.player,"mana_refresh",12000);
            receive(actor);hunter.observeNativePlayerTicks();
        }
        void tick() throws Exception {
            for(var actor:actors)receive(actor);
            if(!ready())return;
            if(!watchesArmed) {
                for(var actor:actors)watches.add(NativeCastCommits.observe(actor.player(),200,receipts::add).orElseThrow());
                watchesArmed=true;
            }
            switch(journey) {
                case ORDINARY -> ordinary();
                case LIMITS -> limits();
                case CHANNELS -> channels();
                case TRANSFER -> transfer();
            }
        }
        boolean ready() throws ReflectiveOperationException {
            for(var actor:actors)if(actor.actualPosts<70||actor.player().tickCount<=0
                    ||(int)read(actor.player(),ServerPlayer.class,"spawnInvulnerableTime")>0
                    ||!level.isPositionEntityTicking(actor.player().blockPosition()))return false;
            return true;
        }
        void receive(Actor actor) {
            for(var packet:actor.nativeOwner.drainOutboundPackets()) {
                if(packet instanceof ClientboundPlayerPositionPacket move)actor.player().connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                if(packet instanceof ClientboundSystemChatPacket chat) {
                    var text=chat.content().getString();
                    if(text.contains("native mana")||text.contains("original mana")||text.contains("mana payment")) {
                        check(actor.notices.size()<24,"Private numeric feedback remains bounded");actor.notices.add(text);
                    }
                }
            }
        }
        void begin(String name) { operation=name;receiptStart=receipts.size();hitStart=hits.size(); }
        CompoundTag row(String name,Actor actor) {
            begin(name);var row=new CompoundTag();row.putString("operation",name);row.putLong("game_time",level.getGameTime());
            row.put("before",balance(actor));return row;
        }
        void finishRow(CompoundTag row,Actor actor,boolean returned) {
            row.putBoolean("native_return",returned);row.put("after",balance(actor));row.putInt("actual_hits",hits.size()-hitStart);
            var paid=new ListTag();for(int i=receiptStart;i<receipts.size();i++)paid.add(receipt(receipts.get(i)));row.put("receipts",paid);operations.add(row);
        }
        boolean cast(String id) {
            check(NativeHunterAccess.hasLearned(player(),PowerAbilities.byId(id).name()),"Actual original learned ability prerequisite: "+id);
            return HunterAbilityRegistry.cast(player(),PowerAbilities.byId(id).name());
        }
        Mob enemy() {
            var target=EntityType.HUSK.create(level);check(target!=null,"Original native target factory exists");
            target.setNoAi(true);target.setNoGravity(true);target.setPos(origin.add(0,0,6));
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);target.setHealth(target.getMaxHealth());
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            check(level.addFreshEntity(target),"Original target joins the loaded level");targets.add(target);return target;
        }

        void ordinary() throws Exception {
            var actor=actor();var state=actor.nativeOwner.state();state.MP=4000.25;
            var none=row("no_target",actor);double before=state.MP;
            boolean returned=cast(ARC);finishRow(none,actor,returned);
            check(returned&&receipts.isEmpty()&&bits(before,state.MP)&&!AbilityCooldowns.isOnCooldown(player(),"huntersgates",ARC),"Original true no-effect path stays unpaid without a cooldown");
            var target=enemy();state.MP=0;var insufficient=row("ordinary_insufficient",actor);
            returned=cast(ARC);finishRow(insufficient,actor,returned);
            check(receipts.isEmpty()&&hits.size()==hitStart&&state.MP==0&&!AbilityCooldowns.isOnCooldown(player(),"huntersgates",ARC),"Original insufficient funds executes no useful effect");
            state.MP=4000.25;int price=HunterMana.cost(player(),AbilityCost.MEDIUM);
            var paid=row("ordinary_fractional_balance",actor);paid.putInt("actual_native_quote",price);before=state.MP;
            returned=cast(ARC);finishRow(paid,actor,returned);
            check(returned&&target.getHealth()<target.getMaxHealth()&&receipts.size()==receiptStart+1,"Actual useful native cast issues exactly one receipt");
            var receipt=receipts.getLast();check(receipt.paidAmount()==price&&bits(receipt.playerManaBefore(),before)
                    &&bits(receipt.playerManaAfter(),state.MP)&&bits(state.MP,before-price),"The int receipt follows its exact actual native MP debit");
            check(AbilityCooldowns.isOnCooldown(player(),"huntersgates",ARC),"Original useful cast owns its native cooldown");
            var original=state.writeNBT(level.registryAccess());var reopened=new SololevelingModVariables.PlayerVariables();
            reopened.readNBT(level.registryAccess(),original.copy());
            check(bits(reopened.MP,state.MP),"Original native capability save/load retains the exact paid fractional MP bits");
            evidence.put("original_capability_serialized",original);evidence.put("original_capability_reopened",reopened.writeNBT(level.registryAccess()));
            player().setGameMode(GameType.CREATIVE);var free=row("original_creative_free",actor);before=state.MP;
            returned=cast("lightning_mantle");finishRow(free,actor,returned);
            check(returned&&bits(before,state.MP)&&receipts.size()==receiptStart,"Original free cast cannot fabricate a positive paid receipt");
            player().setGameMode(GameType.SURVIVAL);finish();
        }

        void limits() throws Exception {
            var actor=actor();var state=actor.nativeOwner.state();var target=enemy();
            String[] names={"rounded_integer_debit","maximum_finite_balance","raw_nan_payload","raw_infinite_balance","raw_negative_balance","finite_earned_stat_quote_overflow"};
            double[] balances={0x1p60,Double.MAX_VALUE,Double.longBitsToDouble(0x7ff8000000000012L),Double.POSITIVE_INFINITY,-1,0};
            for(int i=0;i<names.length;i++) {
                state.Intelligence=i==names.length-1?Integer.MAX_VALUE:100;state.MP=i==names.length-1?HunterMana.maximum(player()):balances[i];
                var row=row(names[i],actor);row.putInt("actual_narrowed_native_quote",HunterMana.cost(player(),AbilityCost.MEDIUM));
                double original=state.MP;float hp=target.getHealth();boolean returned=cast(ARC);finishRow(row,actor,returned);
                row.putString("numeric_status",NativeManaPayments.status(player()));
                check(returned&&bits(original,state.MP)&&bits(hp,target.getHealth())&&receipts.size()==receiptStart
                        &&hits.size()==hitStart&&!AbilityCooldowns.isOnCooldown(player(),"huntersgates",ARC),"Unsupported numeric input refuses before an original useful executor: "+names[i]);
                check(!NativeManaPayments.status(player()).isEmpty(),"The actual affected player has a bounded truthful unsupported status");
            }
            state.Intelligence=100;boolean returned;double before;
            var controls=new Invalidity[]{Invalidity.MANA,Invalidity.CAPABILITY,Invalidity.REGISTRATION};
            String[] operations={"observed_invalid_then_restored","observed_capability_then_restored","observed_registration_then_restored"};
            for(int i=0;i<controls.length;i++) {
                if(i>0){target.discard();target=enemy();}
                state.MP=4000.25;var invalid=row(operations[i],actor);before=state.MP;
                invalidity=controls[i];invalidationSeen=false;
                try { returned=cast(ARC); } finally { invalidity=Invalidity.NONE; }
                finishRow(invalid,actor,returned);
                check(invalidationSeen&&target.getHealth()<target.getMaxHealth()&&bits(state.MP,before)
                        &&actor.nativeOwner.state()==state&&player().server.getPlayerList().getPlayer(player().getUUID())==player()
                        &&receipts.size()==receiptStart&&!AbilityCooldowns.isOnCooldown(player(),"huntersgates",ARC),
                        "An actual reentrant invalidity observation retires the original in-flight payment after restoration: "+controls[i]);
            }
            target.discard();target=enemy();var fresh=row("fresh_valid_invocation",actor);before=state.MP;int price=HunterMana.cost(player(),AbilityCost.MEDIUM);
            returned=cast(ARC);finishRow(fresh,actor,returned);
            check(returned&&target.getHealth()<target.getMaxHealth()&&receipts.size()==receiptStart+1&&bits(state.MP,before-price),
                    "A fresh later actual native invocation is independently valid and pays normally");finish();
        }

        void channels() throws Exception {
            if(phase==0) {
                enemy();var row=row("paid_soul_drain_entry",actor());double before=actor().nativeOwner.state().MP;
                boolean returned=cast(DRAIN);finishRow(row,actor(),returned);check(returned&&receipts.size()==receiptStart+1,"Original Soul Drain admission paid once");
                source=onlySource(DRAIN);drainPrice=receipts.getLast().paidAmount();channelMana=actor().nativeOwner.state().MP;
                check(drainPrice==(int)Math.ceil(HunterMana.maximum(player())*.10)&&bits(channelMana,before-drainPrice),"Actual native 10-percent admission has an exact original integer debit");
                phase=1;phaseTick=level.getGameTime();save();return;
            }
            if(phase==1) {
                if(!source.isRemoved())return;
                check(level.getGameTime()-phaseTick>=60&&sourceTicks.size()>=60&&hits.size()>0,"Original controller ticks and actual hostile damage complete the bounded channel");
                double after=actor().nativeOwner.state().MP;
                check(after>channelMana&&after-channelMana<=drainPrice*.5+8*Math.ulp(after),"Unchanged native fractional return follows real damage and remains within its declared cap plus normal IEEE rounding");
                evidence.putDouble("original_channel_mana_after",after);evidence.putInt("original_channel_entry_paid",drainPrice);
                var row=row("paid_marionette_entry",actor());double before=after;boolean returned=cast(LINK);finishRow(row,actor(),returned);
                check(returned&&receipts.size()==receiptStart+1,"A distinct actual Marionette source pays its original admission");
                source=onlySource(LINK);linkPrice=receipts.getLast().paidAmount();linkMana=actor().nativeOwner.state().MP;
                upkeepPrice=(int)Math.ceil(HunterMana.maximum(player())*.01);
                check(linkPrice==(int)Math.ceil(HunterMana.maximum(player())*.05)&&bits(linkMana,before-linkPrice),"Original five-percent entry price is unchanged");
                phase=2;phaseTick=level.getGameTime();save();return;
            }
            if(!source.isRemoved())return;
            check(injected&&source.controllerAge()==41,"Only a real later original upkeep tick observes the unsupported fixture balance and retires its own source");
            var last=sourceTicks.getCompound(sourceTicks.size()-1);
            check(last.getString("ability").equals(LINK)&&last.getInt("age_before")==40&&last.getInt("age_after")==41
                    &&last.getBoolean("controlled_precision_input")&&bits(Double.longBitsToDouble(last.getLong("mana_before_bits")),Double.MAX_VALUE)
                    &&last.getLong("mana_after_bits")==last.getLong("mana_before_bits"),"Unsupported actual upkeep changes no original MP bits");
            check(bits(injectedPrior,linkMana-upkeepPrice),"An earlier genuine upkeep tick paid exactly one original one-percent debit");
            check(receipts.stream().filter(r->r.abilityId().equals(DRAIN)||r.abilityId().equals(LINK)).count()==2,"Upkeep does not relabel itself as another admission receipt");
            actor().nativeOwner.state().MP=injectedPrior; // Disclosed cleanup of the injected malformed balance, after the preserved actual refusal.
            finish();
        }
        SansSoulController onlySource(String id) {
            var values=level.getEntitiesOfClass(SansSoulController.class,player().getBoundingBox().inflate(32),value->value.ownedBy(player())&&value.sourceAbility().equals(id));
            check(values.size()==1&&values.getFirst().fundedActive()&&values.getFirst().leaseValid(),"One exact original paid source is active: "+id);return values.getFirst();
        }

        void transfer() throws Exception {
            var donor=actors.get(1);var recipient=actor();
            check(NativeHunterAccess.isValidTarget(player(),donor.player()),"Actual opposing players satisfy original native target permission");
            if(phase==0) {
                recipient.nativeOwner.state().MP=4000.25;donor.nativeOwner.state().MP=400.5;
                siphon("ordinary_native_transfer",donor,false);phase=1;phaseTick=level.getGameTime();return;
            }
            if(AbilityCooldowns.isOnCooldown(player(),"huntersgates",SIPHON))return;
            check(level.getGameTime()>phaseTick,"The second native operation waits its actual original cooldown");
            recipient.nativeOwner.state().MP=500.2;donor.nativeOwner.state().MP=1000;
            siphon("ordinary_native_transfer_rounding",donor,true);finish();
        }
        void siphon(String name,Actor donor,boolean rounding) {
            var row=row(name,actor());row.put("donor_before",balance(donor));double a=actor().nativeOwner.state().MP,b=donor.nativeOwner.state().MP;
            float hp=donor.player().getHealth();int price=HunterMana.cost(player(),AbilityCost.MEDIUM);row.putInt("actual_native_quote",price);
            double requested=PowerCatalog.get().abilities().get(SIPHON).steps().stream()
                    .filter(step->step.text("mode","").equals("mana_drain")).findFirst().orElseThrow().number("drain",20);
            row.putDouble("actual_catalogue_drain",requested);
            double transferred=Math.min(Math.min(requested,b),Math.max(0,HunterMana.maximum(player())-a));
            check(requested==20&&transferred==20&&a>=price,"The real catalogue transfer has ordinary affordable native prerequisites");
            boolean returned=cast(SIPHON);finishRow(row,actor(),returned);row.put("donor_after",balance(donor));
            check(returned&&donor.player().getHealth()<hp&&receipts.size()==receiptStart+1,"Original paid Siphon retains actual damage, cooldown and its useful native entry");
            var receipt=receipts.getLast();
            check(bits(donor.nativeOwner.state().MP,b-transferred)&&bits(receipt.playerManaBefore(),a+transferred)
                    &&receipt.paidAmount()==price&&bits(receipt.playerManaAfter(),actor().nativeOwner.state().MP)
                    &&bits(actor().nativeOwner.state().MP,(a+transferred)-price),"Original IEEE transfer writes precede their distinct exact integer entry payment");
            if(rounding)check(!bits(receipt.playerManaBefore()-a,b-donor.nativeOwner.state().MP),
                    "This actual ordinary transfer preserves the original unequal binary rounding instead of silently refusing the earned skill");
            check(AbilityCooldowns.isOnCooldown(player(),"huntersgates",SIPHON),"The useful original Siphon owns its actual native cooldown");
        }

        CompoundTag balance(Actor actor) {
            var row=new CompoundTag();var player=actor.player();var state=actor.nativeOwner.state();
            row.putUUID("player",player.getUUID());row.putString("dimension",player.level().dimension().location().toString());
            row.putLong("game_time",player.level().getGameTime());row.put("original_persistent_data",player.getPersistentData().copy());
            row.putDouble("mana",state.MP);row.putLong("mana_raw_bits",Double.doubleToRawLongBits(state.MP));
            row.putDouble("native_maximum",HunterMana.maximum(player));row.putDouble("intelligence",state.Intelligence);
            row.putDouble("original_effective_intelligence",net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(player));
            row.putBoolean("creative",player.isCreative());row.putInt("actual_player_posts",actor.actualPosts);row.putInt("native_tick_count",player.tickCount);
            row.put("original_variables",state.writeNBT(level.registryAccess()));row.putFloat("health",player.getHealth());
            return row;
        }
        CompoundTag receipt(NativeCastCommits.Receipt receipt) {
            var row=new CompoundTag();row.putUUID("event",receipt.eventId());row.putUUID("actor",receipt.actorId());row.putUUID("session",receipt.castSession());
            row.putString("ability",receipt.abilityId());row.putString("payment_kind",receipt.paymentKind().name());row.putInt("paid",receipt.paidAmount());
            row.putDouble("native_mana_before",receipt.playerManaBefore());row.putDouble("native_mana_after",receipt.playerManaAfter());
            row.putLong("native_mana_before_bits",Double.doubleToRawLongBits(receipt.playerManaBefore()));row.putLong("native_mana_after_bits",Double.doubleToRawLongBits(receipt.playerManaAfter()));
            row.putLong("game_time",receipt.tick());row.putString("catalogue",receipt.catalogueFingerprint());return row;
        }
        void force(BlockPos position) {
            var chunk=new ChunkPos(position);if(tickets.containsKey(chunk.toLong()))return;
            boolean old=level.getForcedChunks().contains(chunk.toLong());tickets.put(chunk.toLong(),old);
            if(!old)level.setChunkForced(chunk.x,chunk.z,true);level.getChunk(chunk.x,chunk.z);
        }
        void finish() throws Exception { completed=true;save();close();helper.succeed(); }
        void save() throws Exception {
            if(path==null)return;
            var root=evidence.copy();root.putInt("schema",2);root.putString("journey",journey.name());root.putBoolean("completed",completed);
            root.put("operations",operations.copy());root.put("actual_native_hits",hits.copy());root.put("actual_source_ticks",sourceTicks.copy());
            root.put("actual_owner_controls",ownerControls.copy());
            var owners=new ListTag();for(var actor:actors) {
                var value=balance(actor);var notices=new ListTag();actor.notices.forEach(text->notices.add(StringTag.valueOf(text)));value.put("actual_private_notices",notices);owners.add(value);
            }root.put("actual_final_owners",owners);NbtIo.writeCompressed(root,path);
        }
        @Override public void close() {
            if(closed)return;closed=true;var cleanups=new ArrayList<Runnable>();
            cleanups.add(()->{try { save(); } catch(Exception failure) { throw new IllegalStateException(failure); }});
            if(registered)cleanups.add(()->NeoForge.EVENT_BUS.unregister(observer));
            watches.forEach(value->cleanups.add(value::close));if(source!=null&&!source.isRemoved())cleanups.add(source::discard);
            targets.forEach(value->cleanups.add(value::discard));actors.forEach(actor->{cleanups.add(()->PowerCombat.clear(actor.player()));cleanups.add(actor.nativeOwner::close);});
            blocks.forEach((pos,state)->cleanups.add(()->level.setBlock(pos,state,3)));
            tickets.forEach((key,old)->{if(!old)cleanups.add(()->level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false));});
            PvpBatchFixture.cleanupAll(cleanups.toArray(Runnable[]::new));
        }
    }

    public static final class Observation {
        private final Fixture fixture;
        Observation(Fixture fixture) { this.fixture=fixture; }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void playerPost(PlayerTickEvent.Post event) {
            if(!(event.getEntity() instanceof ServerPlayer player))return;
            var actor=fixture.sessions.get(player);if(actor==null||fixture.closed)return;
            fixture.check(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(40)
                    .anyMatch(frame->frame.getDeclaringClass()==ServerPlayer.class&&frame.getMethodName().equals("doTick"))),"Elapsed player observations come only from original connected doTick");
            actor.actualPosts++;
        }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void incoming(LivingIncomingDamageEvent event) {
            if(fixture.closed||event.getSource().getEntity()!=fixture.player())return;
            if(!fixture.targets.contains(event.getEntity())&&fixture.actors.stream().noneMatch(a->a.player()==event.getEntity()))return;
            if(fixture.invalidity!=Invalidity.NONE&&!fixture.invalidationSeen) {
                fixture.invalidationSeen=true;
                try { invalidOwnerObservation(); }
                catch(ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
            }
        }
        private void nestedInvalidCast() {
            fixture.check(HunterAbilityRegistry.cast(fixture.player(),PowerAbilities.byId("lightning_mantle").name())
                            &&!AbilityCooldowns.isOnCooldown(fixture.player(),"huntersgates","lightning_mantle"),
                    "The actual nested native registry observes and handles changed ownership or invalid MP before restoration, without executing its ability");
        }
        @SuppressWarnings("unchecked")
        private void invalidOwnerObservation() throws ReflectiveOperationException {
            var player=fixture.player();var owner=fixture.actor().nativeOwner.state();double prior=owner.MP;
            var row=new CompoundTag();row.putString("operation",fixture.operation);row.putString("control",fixture.invalidity.name());
            row.putLong("game_time",fixture.level.getGameTime());row.put("original_before",owner.writeNBT(fixture.level.registryAccess()));
            switch(fixture.invalidity) {
                case MANA -> {
                    owner.MP=Double.longBitsToDouble(0x7ff8000000000012L);
                    try { nestedInvalidCast(); }
                    finally { owner.MP=prior; }
                }
                case CAPABILITY -> {
                    var replacement=new SololevelingModVariables.PlayerVariables();
                    replacement.readNBT(fixture.level.registryAccess(),owner.writeNBT(fixture.level.registryAccess()).copy());
                    fixture.check(player.getData(SololevelingModVariables.PLAYER_VARIABLES_ATTACHMENT)==owner,
                            "The actual native capability is provided by this original attachment");
                    player.setData(SololevelingModVariables.PLAYER_VARIABLES_ATTACHMENT,replacement);
                    try {
                        fixture.check(fixture.actor().nativeOwner.state()==replacement&&replacement!=owner&&bits(replacement.MP,prior),
                                "Original setData exposes a genuinely distinct valid native capability object");
                        row.put("replacement_observed",replacement.writeNBT(fixture.level.registryAccess()));
                        row.putBoolean("actual_capability_replaced",true);nestedInvalidCast();
                        fixture.check(bits(replacement.MP,prior),"The changed owner cannot pay the earlier invocation");
                    } finally {
                        boolean fixtureOwned=player.getData(SololevelingModVariables.PLAYER_VARIABLES_ATTACHMENT)==replacement;
                        if(fixtureOwned)player.setData(SololevelingModVariables.PLAYER_VARIABLES_ATTACHMENT,owner);
                        fixture.check(fixtureOwned,"Cleanup restores only this fixture-owned native attachment replacement");
                    }
                    row.putBoolean("actual_original_capability_restored",fixture.actor().nativeOwner.state()==owner);
                }
                case REGISTRATION -> {
                    var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);
                    var players=(Map<java.util.UUID,ServerPlayer>)field.get(player.server.getPlayerList());
                    fixture.check(players.get(player.getUUID())==player,"The actual original player registration is canonical before the control");
                    players.remove(player.getUUID());
                    try {
                        fixture.check(player.server.getPlayerList().getPlayer(player.getUUID())==null,
                                "The original PlayerList lookup actually observes the temporary absent registration");
                        row.putBoolean("actual_registration_absent",true);nestedInvalidCast();
                    } finally {
                        boolean fixtureOwned=!players.containsKey(player.getUUID());
                        if(fixtureOwned)players.put(player.getUUID(),player);
                        fixture.check(fixtureOwned,"Cleanup does not replace an independently changed native player registration");
                    }
                    row.putBoolean("actual_original_registration_restored",player.server.getPlayerList().getPlayer(player.getUUID())==player);
                }
                default -> throw new IllegalStateException("No active owner invalidation control");
            }
            row.put("original_after_restoration",owner.writeNBT(fixture.level.registryAccess()));fixture.ownerControls.add(row);
        }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void damagePost(LivingDamageEvent.Post event) {
            if(fixture.closed||event.getSource().getEntity()!=fixture.player())return;
            if(!fixture.targets.contains(event.getEntity())&&fixture.actors.stream().noneMatch(a->a.player()==event.getEntity()))return;
            fixture.check(fixture.hits.size()<40,"Native damage observation bound");var row=fixture.pendingDamage.remove(event.getEntity());
            fixture.check(row!=null&&row.getUUID("target").equals(event.getEntity().getUUID()),"Actual damage Post retains this same original target's observed Pre");
            row.putFloat("settled",event.getNewDamage());row.putFloat("health_after",event.getEntity().getHealth());row.putFloat("absorption_after",event.getEntity().getAbsorptionAmount());
            row.put("original_target_after",event.getEntity().saveWithoutId(new CompoundTag()));
            row.putLong("actual_mana_bits",Double.doubleToRawLongBits(fixture.actor().nativeOwner.state().MP));fixture.hits.add(row);
        }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void damagePre(LivingDamageEvent.Pre event) {
            if(fixture.closed||event.getSource().getEntity()!=fixture.player())return;
            if(!fixture.targets.contains(event.getEntity())&&fixture.actors.stream().noneMatch(a->a.player()==event.getEntity()))return;
            fixture.check(!fixture.pendingDamage.containsKey(event.getEntity()),"This fixture does not replace an uncompleted original target hit");
            var row=new CompoundTag();row.putString("operation",fixture.operation);row.putUUID("target",event.getEntity().getUUID());
            row.putLong("game_time",fixture.level.getGameTime());row.putFloat("original_damage",event.getOriginalDamage());row.putFloat("actual_pre",event.getNewDamage());
            row.putFloat("health_before",event.getEntity().getHealth());row.putFloat("absorption_before",event.getEntity().getAbsorptionAmount());
            row.put("original_target_before",event.getEntity().saveWithoutId(new CompoundTag()));fixture.pendingDamage.put(event.getEntity(),row);
        }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void sourcePre(EntityTickEvent.Pre event) {
            if(event.getEntity()!=fixture.source||fixture.closed||fixture.source==null)return;
            var source=fixture.source;boolean input=fixture.phase==2&&source.controllerAge()==40&&!fixture.injected;
            if(input) {
                fixture.injected=true;fixture.injectedPrior=fixture.actor().nativeOwner.state().MP;
                fixture.actor().nativeOwner.state().MP=Double.MAX_VALUE;
            }
            var row=new CompoundTag();row.putUUID("source",source.getUUID());row.putString("ability",source.sourceAbility());
            row.putLong("game_time",fixture.level.getGameTime());row.putInt("age_before",source.controllerAge());
            row.putLong("mana_before_bits",Double.doubleToRawLongBits(fixture.actor().nativeOwner.state().MP));
            row.putBoolean("controlled_precision_input",input);row.putDouble("prior_to_controlled_input",input?fixture.injectedPrior:fixture.actor().nativeOwner.state().MP);
            row.put("original_owner_before",fixture.balance(fixture.actor()));row.put("original_source_before",source.saveWithoutId(new CompoundTag()));
            fixture.sourceBefore=row;
        }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void sourcePost(EntityTickEvent.Post event) {
            if(event.getEntity()!=fixture.source||fixture.closed||fixture.source==null)return;
            try {
                var source=fixture.source;var row=fixture.sourceBefore;fixture.sourceBefore=null;
                fixture.check(row!=null&&row.getUUID("source").equals(source.getUUID())&&row.getLong("game_time")==fixture.level.getGameTime(),"Source Post pairs with its own actual native Pre");
                fixture.check(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(40)
                        .anyMatch(frame->frame.getDeclaringClass()==ServerLevel.class&&frame.getMethodName().equals("tickNonPassenger"))),"Controller observations come only from original level entity ticks");
                row.putInt("age_after",source.controllerAge());row.putBoolean("removed",source.isRemoved());
                row.putLong("mana_after_bits",Double.doubleToRawLongBits(fixture.actor().nativeOwner.state().MP));
                row.put("original_owner_after",fixture.balance(fixture.actor()));row.put("original_source_after",source.saveWithoutId(new CompoundTag()));
                var execution=(FamilyExecution)read(source,LeasedFamilyController.class,"execution");
                for(String key:List.of("refundBudget","submittedDamage","confirmedDamage","refundedMana"))row.putDouble(key,(double)read(execution,FamilyExecution.class,key));
                fixture.check(fixture.sourceTicks.size()<140,"Source tick observation bound");fixture.sourceTicks.add(row);
            } catch(ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        }
    }
}

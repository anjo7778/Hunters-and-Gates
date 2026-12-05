package com.huntersandgates.equipment;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import static com.huntersandgates.equipment.ArtifactActivation.Result;

/** Server-authoritative issuance, renewable ward and consensual local ownership handoff. */
public final class UniqueAegisService {
    public static final int COOLDOWN=3600,DURATION=200,AMPLIFIER=1;
    private static final int OFFER_TICKS=600;
    private static final String TOKEN="huntersgates:eternal_aegis";
    private record Bearer(UUID identity,UUID token,long revision){}
    private record Offer(UUID owner,UUID recipient,UUID token,long expires){}
    private static final Map<MinecraftServer,Offer> OFFERS=new WeakHashMap<>();

    static boolean survival(ServerPlayer p){
        return p!=null&&p.getServer()!=null&&p.getServer().isSameThread()&&p.isAlive()
            &&!p.isSpectator()&&!p.getAbilities().instabuild
            &&!com.huntersandgates.tournament.TournamentSuppression.limited(p)
            &&!com.huntersandgates.tournament.TournamentService.protectedEntity(p);
    }
    private static long now(ServerPlayer p){return p.getServer().overworld().getGameTime();}
    private static Optional<Bearer> bearer(ItemStack stack){
        if(stack==null||!stack.is(ArtifactContent.ETERNAL_AEGIS.get())||stack.getCount()!=1)return Optional.empty();
        var data=stack.get(DataComponents.CUSTOM_DATA);if(data==null)return Optional.empty();
        var root=data.copyTag();if(!root.contains(TOKEN,Tag.TAG_COMPOUND))return Optional.empty();
        try{
            var tag=root.getCompound(TOKEN);
            if(!tag.hasUUID("identity")||!tag.hasUUID("token")||!tag.contains("revision",Tag.TAG_LONG)||tag.getLong("revision")<0)
                return Optional.empty();
            var identity=tag.getUUID("identity");var token=tag.getUUID("token");
            if(identity.equals(token))return Optional.empty();
            return Optional.of(new Bearer(identity,token,tag.getLong("revision")));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    public static boolean hasToken(ItemStack stack){return bearer(stack).isPresent();}
    public static boolean authorized(UniqueAegisLedger.Claim claim,UUID actor,ItemStack stack){
        return claim!=null&&claim.owner().equals(actor)&&bearer(stack).filter(b->b.identity().equals(claim.identity())
            &&b.token().equals(claim.token())&&b.revision()==claim.revision()).isPresent();
    }
    private static ItemStack stamp(ItemStack stack,UniqueAegisLedger.Claim claim){
        var next=stack.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,next,tag->{
            var t=new CompoundTag();t.putUUID("identity",claim.identity());t.putUUID("token",claim.token());
            t.putLong("revision",claim.revision());tag.put(TOKEN,t);
        });
        return next;
    }
    public static Result awaken(ServerPlayer player,InteractionHand hand){
        if(!survival(player))return Result.INELIGIBLE;
        var frame=player.getItemInHand(hand).copy();
        if(!frame.is(ArtifactContent.AEGIS_FRAME.get())||frame.getCount()!=1)return Result.INELIGIBLE;
        var ledger=UniqueAegisLedger.get(player.getServer());
        if(ledger.issued())return Result.UNAVAILABLE;
        var other=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        var core=player.getItemInHand(other).copy();
        var discovery=ledger.discovery().orElse(null);
        if(!NativeAegisDiscovery.authentic(discovery,player.getUUID(),core))return Result.INELIGIBLE;
        try(var observation=NativeAegisHistory.playerRestore(player,hand,ledger,discovery,frame,core)){
        var claim=ledger.issue(player.getUUID(),discovery).orElse(null);
        if(claim==null)return Result.UNAVAILABLE;
        try{
            if(!ItemStack.matches(player.getItemInHand(hand),frame)||!ItemStack.matches(player.getItemInHand(other),core)){
                ledger.rollbackIssue(claim);return Result.SLOT_CHANGED;
            }
            var output=stamp(new ItemStack(ArtifactContent.ETERNAL_AEGIS.get()),claim);
            observation.observe();
            player.setItemInHand(other,ItemStack.EMPTY);
            observation.observe();
            player.setItemInHand(hand,output);
            boolean completed=ItemStack.matches(player.getItemInHand(hand),output)&&player.getItemInHand(other).isEmpty();
            if(completed)observation.committed();
            return completed?Result.ACTIVATED:Result.SLOT_CHANGED;
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Unique Aegis issuance failed; retaining reserved world identity",failure);
            return Result.UNAVAILABLE;
        }
        }
    }
    /** One atomic custody write consumes the original discovered core and owned frame. */
    public interface AwakeningAccess {
        ItemStack frame();
        ItemStack core();
        boolean replace(ItemStack expectedFrame,ItemStack expectedCore,ItemStack restored);
    }
    /**
     * Native NPC first issuance uses the same discovery and world claim as a
     * player. The caller authenticates the real stable owner/body and both sole
     * escrow originals; it cannot substitute an item preview or unpaid output.
     */
    public static Result awakenNpc(net.minecraft.world.entity.LivingEntity actor,UUID owner,AwakeningAccess slots,
                                  java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> authorizedActor){
        if(owner==null||slots==null||!npcEligible(actor,authorizedActor))return Result.INELIGIBLE;
        var frame=slots.frame().copy();var core=slots.core().copy();
        if(!frame.is(ArtifactContent.AEGIS_FRAME.get())||frame.getCount()!=1)return Result.INELIGIBLE;
        var ledger=UniqueAegisLedger.get(actor.getServer());
        if(ledger.issued())return Result.UNAVAILABLE;
        var discovery=ledger.discovery().orElse(null);
        if(!NativeAegisDiscovery.authentic(discovery,owner,core))return Result.INELIGIBLE;
        var claim=ledger.issue(owner,discovery).orElse(null);
        if(claim==null)return Result.UNAVAILABLE;
        try{
            if(!npcEligible(actor,authorizedActor)||!ItemStack.matches(slots.frame(),frame)||!ItemStack.matches(slots.core(),core)){
                ledger.rollbackIssue(claim);return Result.SLOT_CHANGED;
            }
            var output=stamp(new ItemStack(ArtifactContent.ETERNAL_AEGIS.get()),claim);
            if(slots.replace(frame,core,output)&&ItemStack.matches(slots.frame(),output)&&slots.core().isEmpty())return Result.ACTIVATED;
            // Any partial/unknown custody write keeps the global identity
            // reserved. Only proof that both originals are untouched can undo it.
            if(ItemStack.matches(slots.frame(),frame)&&ItemStack.matches(slots.core(),core))ledger.rollbackIssue(claim);
            return Result.SLOT_CHANGED;
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Unique NPC Aegis issuance failed; retaining reserved world identity",failure);
            return Result.UNAVAILABLE;
        }
    }
    public static Result activate(ServerPlayer player,ArtifactActivation.Access slot){
        if(!survival(player)||slot==null)return Result.INELIGIBLE;
        var ledger=UniqueAegisLedger.get(player.getServer());var claim=ledger.current().orElse(null);
        var before=slot.read().copy();
        if(!authorized(claim,player.getUUID(),before)||player.hasEffect(MobEffects.ABSORPTION)
            ||player.getAbsorptionAmount()>0F)return Result.INELIGIBLE;
        long tick=now(player);
        if(tick<claim.readyAt()||player.getCooldowns().isOnCooldown(before.getItem())){
            long remaining=claim.readyAt()-tick;
            if(remaining>0&&remaining<=COOLDOWN&&!player.getCooldowns().isOnCooldown(before.getItem()))
                player.getCooldowns().addCooldown(before.getItem(),(int)remaining);
            return Result.COOLDOWN;
        }
        if(tick<0||tick>Long.MAX_VALUE-COOLDOWN)return Result.UNAVAILABLE;
        var nextClaim=ledger.transition(claim,player.getUUID(),tick+COOLDOWN).orElse(null);
        if(nextClaim==null)return Result.UNAVAILABLE;
        var after=stamp(before,nextClaim);
        try{
            if(!slot.replace(before,after)){
                if(ItemStack.matches(slot.read(),before))ledger.rollbackTransition(nextClaim,claim);
                return Result.SLOT_CHANGED;
            }
            if(!player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,DURATION,AMPLIFIER))){
                if(slot.replace(after,before))ledger.rollbackTransition(nextClaim,claim);
                return Result.EFFECT_REJECTED;
            }
            player.getCooldowns().addCooldown(after.getItem(),COOLDOWN);
            return Result.ACTIVATED;
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Unique Aegis activation failed; retaining new token",failure);
            return Result.UNAVAILABLE;
        }
    }
    /**
     * Trusted server custody boundary. The caller must authenticate both stable
     * owners and provide the actual sole held/escrow slot, not an item preview.
     * A transition always rotates the world token and never shortens cooldown.
     */
    public static Result rotateCustody(MinecraftServer server,UUID from,UUID to,ArtifactActivation.Access slot){
        if(server==null||!server.isSameThread()||from==null||to==null||slot==null)return Result.INELIGIBLE;
        var ledger=UniqueAegisLedger.get(server);var claim=ledger.current().orElse(null);
        var before=slot.read().copy();
        if(!authorized(claim,from,before))return Result.INELIGIBLE;
        var next=ledger.transition(claim,to,claim.readyAt()).orElse(null);
        if(next==null)return Result.UNAVAILABLE;
        try{
            var after=stamp(before,next);
            if(slot.replace(before,after)&&ItemStack.matches(slot.read(),after))return Result.ACTIVATED;
            if(ItemStack.matches(slot.read(),before))ledger.rollbackTransition(next,claim);
            return Result.SLOT_CHANGED;
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Unique Aegis custody transition failed; retaining authoritative reservation",failure);
            return Result.UNAVAILABLE;
        }
    }
    public static Result activateNpc(net.minecraft.world.entity.LivingEntity actor,UUID owner,ArtifactActivation.Access slot,
                                     java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> authorizedActor){
        if(!npcEligible(actor,authorizedActor)||owner==null||slot==null||actor.hasEffect(MobEffects.ABSORPTION)
                ||actor.getAbsorptionAmount()>0)return Result.INELIGIBLE;
        var server=actor.getServer();var ledger=UniqueAegisLedger.get(server);var claim=ledger.current().orElse(null);
        var before=slot.read().copy();long tick=server.overworld().getGameTime();
        if(!authorized(claim,owner,before))return Result.INELIGIBLE;
        if(tick<claim.readyAt())return Result.COOLDOWN;
        if(tick<0||tick>Long.MAX_VALUE-COOLDOWN)return Result.UNAVAILABLE;
        var next=ledger.transition(claim,owner,tick+COOLDOWN).orElse(null);
        if(next==null)return Result.UNAVAILABLE;
        try{
            var after=stamp(before,next);
            if(!slot.replace(before,after)||!ItemStack.matches(slot.read(),after)){
                if(ItemStack.matches(slot.read(),before))ledger.rollbackTransition(next,claim);
                return Result.SLOT_CHANGED;
            }
            if(!npcEligible(actor,authorizedActor)||actor.hasEffect(MobEffects.ABSORPTION)||actor.getAbsorptionAmount()>0
                    ||!actor.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,DURATION,AMPLIFIER))){
                if(slot.replace(after,before)&&ItemStack.matches(slot.read(),before))ledger.rollbackTransition(next,claim);
                return Result.EFFECT_REJECTED;
            }
            return Result.ACTIVATED;
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Unique NPC Aegis activation failed; retaining new token",failure);
            return Result.UNAVAILABLE;
        }
    }
    private static boolean npcEligible(net.minecraft.world.entity.LivingEntity actor,
            java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> authorizedActor){
        return actor!=null&&!(actor instanceof net.minecraft.world.entity.player.Player)&&actor.isAlive()&&!actor.isRemoved()
            &&actor.level() instanceof net.minecraft.server.level.ServerLevel level&&level.getServer().isSameThread()
            &&!com.huntersandgates.tournament.TournamentSuppression.limited(actor)
            &&!com.huntersandgates.tournament.TournamentService.protectedEntity(actor)
            &&!com.huntersandgates.platform.PowerOperations.suppressed(actor)
            &&!com.huntersandgates.platform.PowerOperations.phasing(actor)
            &&authorizedActor!=null&&authorizedActor.test(actor);
    }
    private static boolean nearby(ServerPlayer owner,ServerPlayer recipient){
        return survival(owner)&&survival(recipient)&&owner!=recipient&&owner.getServer()==recipient.getServer()
            &&owner.serverLevel()==recipient.serverLevel()&&owner.distanceToSqr(recipient)<=64;
    }
    public static boolean offer(ServerPlayer owner,ServerPlayer recipient){
        if(!nearby(owner,recipient))return false;
        var claim=UniqueAegisLedger.get(owner.getServer()).current().orElse(null);
        if(!authorized(claim,owner.getUUID(),owner.getMainHandItem()))return false;
        long tick=now(owner);if(tick<0||tick>Long.MAX_VALUE-OFFER_TICKS)return false;
        OFFERS.put(owner.getServer(),new Offer(owner.getUUID(),recipient.getUUID(),claim.token(),tick+OFFER_TICKS));
        recipient.displayClientMessage(Component.translatable("message.huntersgates.aegis.offer_received",owner.getGameProfile().getName()),false);
        return true;
    }
    public static boolean accept(ServerPlayer recipient,ServerPlayer owner){
        if(!nearby(owner,recipient)||!recipient.getMainHandItem().isEmpty())return false;
        var server=owner.getServer();var offer=OFFERS.get(server);
        if(offer==null||!offer.owner().equals(owner.getUUID())||!offer.recipient().equals(recipient.getUUID())||now(owner)>=offer.expires())return false;
        var ledger=UniqueAegisLedger.get(server);var claim=ledger.current().orElse(null);
        var before=owner.getMainHandItem().copy();
        if(!authorized(claim,owner.getUUID(),before)||!offer.token().equals(claim.token()))return false;
        // The recipient explicitly accepts while the current bearer still
        // holds the exact item. Rotate ownership/token before either hand write.
        try(var observation=NativeAegisHistory.handoff(owner,recipient,ledger,claim,before)){
        OFFERS.remove(server);
        var next=ledger.transition(claim,recipient.getUUID(),claim.readyAt()).orElse(null);
        if(next==null)return false;
        try{
            if(!ItemStack.matches(owner.getMainHandItem(),before)||!recipient.getMainHandItem().isEmpty()){
                ledger.rollbackTransition(next,claim);return false;
            }
            var output=stamp(before,next);
            observation.observe();
            owner.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            observation.observe();
            recipient.setItemInHand(InteractionHand.MAIN_HAND,output);
            boolean completed=owner.getMainHandItem().isEmpty()&&ItemStack.matches(recipient.getMainHandItem(),output);
            if(completed)observation.committed();
            return completed;
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Unique Aegis transfer failed; retaining authoritative changed ownership",failure);
            return false;
        }
        }
    }
    private UniqueAegisService(){}
}

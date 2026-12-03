package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import static com.huntersandgates.families.sans.OsteoforgeEscrowRules.*;

/**
 * Durable native equipment recovery. The actual paid controller must write
 * PREPARED immediately before its synchronous substitution, then HELD after
 * verifying the new stack. This checkpoint exposes no manifestation or
 * equipment-grant entry point. Recovery is independent of current awakening
 * so revocation cannot strand a real item.
 */
public final class OsteoforgeEquipmentEscrow {
    public static final String MARKER="huntersgates_osteoforge";
    private static final int SCHEMA=1;
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<CompoundTag>> STATE=ATTACHMENTS.register("sans_osteoforge_escrow",
            ()->AttachmentType.builder(()->new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    public enum Recovery { NONE, RETURNED, WAIT_FOR_SPACE, QUARANTINED }
    private record Saved(UUID source,int originalSlot,int returnSlot,Phase phase,ItemStack original){}
    private OsteoforgeEquipmentEscrow(){}
    static void register(IEventBus bus){ATTACHMENTS.register(bus);}
    private static boolean thread(ServerPlayer player){
        return player!=null&&player.level() instanceof ServerLevel level&&level.getServer().isSameThread();
    }
    private static boolean identity(UUID id){return id!=null&&(id.getMostSignificantBits()!=0||id.getLeastSignificantBits()!=0);}

    /** Reserved marker, never a valid ordinary item for trading or storage. */
    public static boolean marked(ItemStack stack){
        if(stack==null||stack.isEmpty())return false;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data!=null&&data.copyTag().contains(MARKER);
    }

    /** The future paid source may take this exact snapshot before changing the real hand.
     * The caller must commit the replacement synchronously; no item is granted here. */
    static CompoundTag prepared(ServerPlayer owner,UUID source,int slot,ItemStack original){
        if(!thread(owner)||!identity(source)||source.equals(owner.getUUID())||slot<0||slot>=9
                ||original==null||marked(original)||!ItemStack.matches(original,owner.getInventory().getItem(slot)))
            throw new IllegalArgumentException("Invalid native equipment escrow");
        var tag=new CompoundTag();
        tag.putInt("schema",SCHEMA);tag.putUUID("owner",owner.getUUID());tag.putUUID("source",source);
        tag.putInt("original_slot",slot);tag.putInt("return_slot",-1);tag.putString("phase",Phase.PREPARED.name());
        var serialized=original.saveOptional(owner.registryAccess());
        if(!(serialized instanceof CompoundTag item))throw new IllegalArgumentException("Original item is not serializable");
        tag.put("original",item.copy());return tag;
    }
    private static Optional<Saved> read(ServerPlayer player,CompoundTag tag){
        try{
            if(!tag.getAllKeys().equals(Set.of("schema","owner","source","original_slot","return_slot","phase","original"))
                    ||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=SCHEMA
                    ||!tag.hasUUID("owner")||!player.getUUID().equals(tag.getUUID("owner"))
                    ||!tag.hasUUID("source")||!identity(tag.getUUID("source"))||player.getUUID().equals(tag.getUUID("source"))
                    ||!tag.contains("original_slot",Tag.TAG_INT)||!tag.contains("return_slot",Tag.TAG_INT)
                    ||!tag.contains("phase",Tag.TAG_STRING)||!tag.contains("original",Tag.TAG_COMPOUND))return Optional.empty();
            var phase=Phase.valueOf(tag.getString("phase"));
            int slot=tag.getInt("original_slot"),destination=tag.getInt("return_slot");
            if(slot<0||slot>=9||(phase==Phase.RETURNING?(destination<0||destination>=MAIN_SLOTS):destination!=-1))
                return Optional.empty();
            var encoded=tag.getCompound("original");
            // Nonempty but unparseable native stacks must never become an empty
            // recovery. Retain the original tag for later compatible recovery.
            ItemStack original=encoded.isEmpty()?ItemStack.EMPTY:ItemStack.parse(player.registryAccess(),encoded).orElse(null);
            if(original==null||!encoded.isEmpty()&&original.isEmpty()||marked(original))return Optional.empty();
            return Optional.of(new Saved(tag.getUUID("source"),slot,destination,phase,original));
        }catch(RuntimeException invalid){return Optional.empty();}
    }

    /**
     * This recovery-only candidate has no live manifestation source.
     * The eventual custody owner must retire its paid source before recovery.
     * All writes to the journal and the inventory take place synchronously on
     * the owning server thread; the player save contains both attachments and
     * inventory. A journaled return is the only HELD->RETURNING completion proof.
     */
    static boolean heldBy(ServerPlayer player,UUID source,int slot){
        return thread(player)&&player.hasData(STATE)&&read(player,player.getData(STATE))
                .filter(s->s.source().equals(source)&&s.originalSlot()==slot&&s.phase()==Phase.HELD).isPresent();
    }
    static boolean commitHeld(ServerPlayer player,UUID source,int slot){
        if(!thread(player)||!player.hasData(STATE))return false;
        var raw=player.getData(STATE);var saved=read(player,raw);
        if(saved.filter(s->s.source().equals(source)&&s.originalSlot()==slot&&s.phase()==Phase.PREPARED).isEmpty()
                ||OsteoforgeManifestation.request(player.getInventory().getItem(slot))
                    .filter(r->r.owner().equals(player.getUUID())&&r.source().equals(source)&&r.generation()==1).isEmpty())return false;
        var held=raw.copy();held.putString("phase",Phase.HELD.name());player.setData(STATE,held);return true;
    }
    public static Recovery recover(ServerPlayer player){
        if(!thread(player))return Recovery.QUARANTINED;
        return OsteoforgeManifestation.retireForRecovery(player).orElseGet(()->recoverRetired(player));
    }
    static Recovery recoverRetired(ServerPlayer player){
        if(!thread(player))return Recovery.QUARANTINED;
        if(!player.hasData(STATE)){
            if(purgeMarkers(player))sync(player);
            return Recovery.NONE;
        }
        var raw=player.getData(STATE);
        var saved=read(player,raw);
        if(saved.isEmpty())return Recovery.QUARANTINED;
        var escrow=saved.get();
        var inventory=player.getInventory();
        if(inventory.getContainerSize()<MAIN_SLOTS)return Recovery.QUARANTINED;
        var slots=new Slot[MAIN_SLOTS];
        for(int i=0;i<slots.length;i++){
            var actual=inventory.getItem(i);
            slots[i]=actual.isEmpty()?Slot.EMPTY:marked(actual)?Slot.MANIFESTED:
                    ItemStack.matches(actual,escrow.original())?Slot.ORIGINAL:Slot.OTHER;
        }
        var decision=OsteoforgeEscrowRules.recover(escrow.phase(),escrow.originalSlot(),escrow.returnSlot(),
                escrow.original().isEmpty(),slots);
        // Strip only the dedicated temporary marker, never normal real equipment.
        // This also removes stale, copied or foreign manifestations in armor,
        // offhand and the current native cursor.
        boolean changed=purgeMarkers(player);
        if(decision.action()==Action.WAIT){
            if(changed)sync(player);
            return Recovery.WAIT_FOR_SPACE;
        }
        if(decision.action()==Action.PLACE){
            int destination=decision.slot();
            if(!inventory.getItem(destination).isEmpty()){
                if(changed)sync(player);
                return Recovery.WAIT_FOR_SPACE;
            }
            var returning=raw.copy();
            returning.putString("phase",Phase.RETURNING.name());returning.putInt("return_slot",destination);
            player.setData(STATE,returning);
            inventory.setItem(destination,escrow.original().copy());
            if(!ItemStack.matches(inventory.getItem(destination),escrow.original())){
                sync(player);return Recovery.QUARANTINED;
            }
        }
        player.removeData(STATE);sync(player);return Recovery.RETURNED;
    }
    private static boolean purgeMarkers(ServerPlayer player){
        boolean changed=false;var inventory=player.getInventory();
        for(int slot=0;slot<inventory.getContainerSize();slot++){
            if(marked(inventory.getItem(slot))){inventory.setItem(slot,ItemStack.EMPTY);changed=true;}
        }
        if(marked(player.containerMenu.getCarried())){player.containerMenu.setCarried(ItemStack.EMPTY);changed=true;}
        if(player.containerMenu!=player.inventoryMenu&&marked(player.inventoryMenu.getCarried())){
            player.inventoryMenu.setCarried(ItemStack.EMPTY);changed=true;
        }
        return changed;
    }
    private static void sync(ServerPlayer player){
        player.getInventory().setChanged();player.inventoryMenu.broadcastChanges();
        if(player.containerMenu!=player.inventoryMenu)player.containerMenu.broadcastChanges();
    }
    /** No temporary weapon is a valid dropped-world item, even if copied or moved
     * by an external mod. This is a drop guard, not full third-party custody proof. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void dropped(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide&&event.getEntity() instanceof ItemEntity item&&marked(item.getItem()))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer player)recover(player);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer player)recover(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)recover(player);
    }
    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer player)recover(player);
    }
}

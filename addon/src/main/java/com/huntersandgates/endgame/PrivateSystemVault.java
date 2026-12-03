package com.huntersandgates.endgame;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** An actual native chest menu on the same player's saved data as their inventory.
 * No world storage block, global item escrow, public view, new XP or rank owner. */
public final class PrivateSystemVault {
    public static final int BASE_SLOTS=27, EXPANDED_SLOTS=54, EXPANSION_LEVEL=100;
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA=ATTACHMENTS.register("private_system_vault",
        ()->AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    // One active menu container per actual ServerPlayer object. No UUID-global
    // inventory copy or cross-player access. Closing/replacing a menu releases it.
    private static final WeakHashMap<ServerPlayer,VaultContainer> ACTIVE=new WeakHashMap<>();
    private record Decoded(int size,List<ItemStack> stacks){}
    private PrivateSystemVault(){}

    private static Optional<Decoded> read(ServerPlayer player){
        if(!player.hasData(DATA))return Optional.of(new Decoded(BASE_SLOTS,List.of()));
        var saved=player.getData(DATA);
        try{
            if(!saved.contains("schema",Tag.TAG_INT)||saved.getInt("schema")!=1
                ||!saved.hasUUID("owner")||!saved.getUUID("owner").equals(player.getUUID())
                ||!saved.contains("size",Tag.TAG_INT)||!(saved.get("items") instanceof ListTag rows))
                return Optional.empty();
            int size=saved.getInt("size");
            if((size!=BASE_SLOTS&&size!=EXPANDED_SLOTS)||rows.size()>size
                ||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)return Optional.empty();
            var slots=new java.util.ArrayList<ItemStack>(java.util.Collections.nCopies(size,ItemStack.EMPTY));
            var seen=new java.util.HashSet<Integer>();
            for(var raw:rows){
                var row=(CompoundTag)raw;
                if(!row.contains("slot",Tag.TAG_INT)||!row.contains("stack",Tag.TAG_COMPOUND))return Optional.empty();
                int slot=row.getInt("slot");
                if(slot<0||slot>=size||!seen.add(slot))return Optional.empty();
                var stack=ItemStack.parseOptional(player.registryAccess(),row.getCompound("stack"));
                if(stack.isEmpty()||stack.getCount()>stack.getMaxStackSize()
                    ||!stack.save(player.registryAccess()).equals(row.getCompound("stack")))return Optional.empty();
                slots.set(slot,stack);
            }
            return Optional.of(new Decoded(size,List.copyOf(slots)));
        }catch(RuntimeException invalid){
            return Optional.empty(); // Preserve original bytes instead of silently dropping unknown items.
        }
    }

    /** Native level is only an unlock input; earned capacity never shrinks. */
    public static int capacity(int saved,int nativeLevel){
        if(saved!=BASE_SLOTS&&saved!=EXPANDED_SLOTS)throw new IllegalArgumentException("Invalid saved vault capacity");
        return saved==EXPANDED_SLOTS||nativeLevel>=EXPANSION_LEVEL?EXPANDED_SLOTS:BASE_SLOTS;
    }
    public static boolean open(ServerPlayer player){
        if(!PrivateSystemArchive.eligible(player))return false;
        if(ACTIVE.containsKey(player))player.closeContainer();
        // Never replace another live vault session; vanilla closes ordinary menus.
        if(ACTIVE.containsKey(player))return false;
        var decoded=read(player).orElse(null);
        if(decoded==null){
            player.sendSystemMessage(Component.literal("[System] Saved vault data could not be read; it has been left unchanged."));
            return false;
        }
        var size=capacity(decoded.size(),NativeHunterAccess.level(player));
        var container=new VaultContainer(player,size,decoded.stacks());
        ACTIVE.put(player,container);
        boolean opened=false;
        try{
            container.persist(); // Creation/expansion only; no items moved here.
            opened=player.openMenu(new SimpleMenuProvider((id,inventory,viewer)->
                size==BASE_SLOTS?ChestMenu.threeRows(id,inventory,container):ChestMenu.sixRows(id,inventory,container),
                Component.literal("System Vault"))).isPresent();
            return opened;
        }finally{
            if(!opened)ACTIVE.remove(player,container);
        }
    }

    // Every actual slot mutation is already written to the player's attachment.
    // Do not retain a stale server-player/container pair across disconnect or clone,
    // or write old contents over the new native player's copy-on-death attachment.
    @SubscribeEvent public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)ACTIVE.remove(player);
    }
    @SubscribeEvent public static void cloned(PlayerEvent.Clone event){
        if(event.getOriginal() instanceof ServerPlayer original)ACTIVE.remove(original);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        ACTIVE.keySet().removeIf(player->player.getServer()==event.getServer());
    }

    private static final class VaultContainer extends SimpleContainer {
        private final ServerPlayer owner;
        private final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> openedDimension;
        private boolean initialized;
        private VaultContainer(ServerPlayer owner,int size,List<ItemStack> initial){
            super(size);this.owner=owner;this.openedDimension=owner.level().dimension();
            for(int i=0;i<initial.size();i++)if(!initial.get(i).isEmpty())super.setItem(i,initial.get(i).copy());
            initialized=true;
        }
        @Override public boolean stillValid(Player viewer){
            return viewer==owner&&ACTIVE.get(owner)==this&&PrivateSystemArchive.eligible(owner)
                &&owner.level().dimension().equals(openedDimension);
        }
        @Override public void setChanged(){
            super.setChanged();
            if(initialized&&ACTIVE.get(owner)==this)persist();
        }
        @Override public void stopOpen(Player viewer){
            if(viewer==owner&&ACTIVE.get(owner)==this){
                persist();ACTIVE.remove(owner,this);
            }
        }
        private void persist(){
            if(!owner.getServer().isSameThread())throw new IllegalStateException("Private vault must be saved on the server thread");
            var saved=new CompoundTag();saved.putInt("schema",1);saved.putUUID("owner",owner.getUUID());
            saved.putInt("size",getContainerSize());
            var rows=new ListTag();
            for(int slot=0;slot<getContainerSize();slot++){
                var item=getItem(slot);if(item.isEmpty())continue;
                var row=new CompoundTag();row.putInt("slot",slot);
                row.put("stack",item.save(owner.registryAccess()));rows.add(row);
            }
            saved.put("items",rows);
            owner.setData(DATA,saved);
        }
    }
}

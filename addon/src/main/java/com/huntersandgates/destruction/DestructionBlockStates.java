package com.huntersandgates.destruction;

import java.util.HashSet;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Canonical registry names and properties. Block entity payloads are never copied. */
public final class DestructionBlockStates {
    private DestructionBlockStates(){}
    public static String encode(BlockState state) {
        var result=new StringBuilder(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        state.getValues().entrySet().stream().sorted(java.util.Comparator.comparing(e->e.getKey().getName()))
                .forEach(e->result.append('|').append(e.getKey().getName()).append('=').append(value(e.getKey(),e.getValue())));
        return result.toString();
    }
    @SuppressWarnings({"rawtypes","unchecked"}) private static String value(Property property,Comparable value){return property.getName(value);}
    public static Optional<BlockState> decode(String encoded) {
        if(encoded==null||encoded.length()>DestructionLedger.MAX_STRING_BYTES)return Optional.empty();
        String[] parts=encoded.split("\\|",-1);ResourceLocation id=ResourceLocation.tryParse(parts[0]);
        if(id==null||!BuiltInRegistries.BLOCK.containsKey(id))return Optional.empty();
        var block=BuiltInRegistries.BLOCK.get(id);BlockState state=block.defaultBlockState();var seen=new HashSet<String>();
        for(int i=1;i<parts.length;i++) {
            String[] pair=parts[i].split("=",-1);if(pair.length!=2||!seen.add(pair[0]))return Optional.empty();
            Property<?> property=block.getStateDefinition().getProperty(pair[0]);if(property==null)return Optional.empty();
            state=withValue(state,property,pair[1]);if(state==null)return Optional.empty();
        }
        return encode(state).equals(encoded)?Optional.of(state):Optional.empty();
    }
    private static <T extends Comparable<T>> BlockState withValue(BlockState state,Property<T> property,String value) {
        var decoded=property.getValue(value);return decoded.isPresent()?state.setValue(property,decoded.get()):null;
    }
}

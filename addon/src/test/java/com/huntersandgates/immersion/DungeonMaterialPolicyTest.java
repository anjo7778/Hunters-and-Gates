package com.huntersandgates.immersion;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DungeonMaterialPolicyTest {
    @Test void onlyOneBoundedProvenNativeGuildCanOwnAutonomousDungeonWork(){
        UUID guild=UUID.randomUUID(),other=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(),id->guild));
        assertEquals(guild,DungeonMaterialPolicy.unanimousGuild(List.of(a,b),id->guild));
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(a,b),id->id.equals(a)?guild:other));
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(a,b),id->id.equals(a)?guild:null));
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(a,a),id->guild));
        var roster=new ArrayList<UUID>();
        for(int i=0;i<64;i++)roster.add(UUID.randomUUID());
        assertEquals(guild,DungeonMaterialPolicy.unanimousGuild(roster,id->guild));
        roster.add(UUID.randomUUID());
        assertNull(DungeonMaterialPolicy.unanimousGuild(roster,id->guild));
    }
}

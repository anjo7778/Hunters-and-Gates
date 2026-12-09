package com.huntersandgates.food;

import com.google.gson.JsonParser;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Codec/state controls only. These do not claim native admission, movement,
 * completed primary writes, entity-section removal or a crash/restart pass. */
final class FoodLivestockCustodyTest {
    private static final String DIMENSION="minecraft:overworld";
    private static final String SITE=FoodEconomy.businessId("roster",FoodEconomy.BusinessKind.LIVESTOCK);
    private static final UUID FIRST=new UUID(0,1),NEWBORN=new UUID(0,2);
    private static final FoodCatalog.Recipe BREEDING=FoodCatalog.recipes().stream()
            .filter(recipe->recipe.id().equals("huntersgates:herd_breeding")).findFirst().orElseThrow();
    private static FoodLivestockCustody.Roster herd(Map<UUID,String> members){
        return new FoodLivestockCustody.Roster(DIMENSION,"LIVESTOCK",members);
    }
    private static Map<String,FoodLivestockCustody.Roster> roundTrip(Map<String,FoodLivestockCustody.Roster> rosters){
        return FoodLivestockCustody.readRosters(FoodLivestockCustody.writeRosters(rosters));
    }

    @Test void initializedEmptyNeverBecomesMissingAuthority(){
        var absent=roundTrip(Map.of());var empty=roundTrip(Map.of(SITE,herd(Map.of())));
        assertFalse(absent.containsKey(SITE));assertTrue(empty.containsKey(SITE));
        assertFalse(empty.get(SITE).owns(DIMENSION,FIRST,"minecraft:cow"));
        assertEquals(Map.of(SITE,herd(Map.of())),empty);
    }

    @Test void identitiesBindExactDimensionAndSpeciesAndRemainImmutable(){
        var source=new LinkedHashMap<UUID,String>();source.put(FIRST,"minecraft:cow");
        var roster=roundTrip(Map.of(SITE,herd(source))).get(SITE);source.clear();
        assertTrue(roster.owns(DIMENSION,FIRST,"minecraft:cow"));
        assertFalse(roster.owns("minecraft:the_nether",FIRST,"minecraft:cow"));
        assertFalse(roster.owns(DIMENSION,FIRST,"minecraft:pig"));
        assertFalse(roster.owns(DIMENSION,NEWBORN,"minecraft:cow"));
        assertThrows(UnsupportedOperationException.class,()->roster.members().clear());
    }

    @Test void codecsRejectDuplicateIdentitiesWithinAndAcrossSites(){
        var rows=FoodLivestockCustody.writeRosters(Map.of(SITE,herd(Map.of(FIRST,"minecraft:cow"))));
        var repeated=rows.copy();repeated.getCompound(0).getList("members",Tag.TAG_COMPOUND)
                .add(repeated.getCompound(0).getList("members",Tag.TAG_COMPOUND).getCompound(0).copy());
        assertThrows(IllegalArgumentException.class,()->FoodLivestockCustody.readRosters(repeated));
        var second=rows.getCompound(0).copy();second.putString("site","other:livestock");rows.add(second);
        assertThrows(IllegalArgumentException.class,()->FoodLivestockCustody.readRosters(rows));
    }

    @Test void codecsRejectDuplicateSiteAndWrongSpeciesKind(){
        var rows=FoodLivestockCustody.writeRosters(Map.of(SITE,herd(Map.of())));rows.add(rows.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class,()->FoodLivestockCustody.readRosters(rows));
        assertThrows(IllegalArgumentException.class,()->herd(Map.of(FIRST,"minecraft:cod")));
        assertThrows(IllegalArgumentException.class,()->new FoodLivestockCustody.Roster(DIMENSION,"FISHERY",Map.of(FIRST,"minecraft:cow")));
        assertThrows(IllegalArgumentException.class,()->new FoodLivestockCustody.Roster(DIMENSION,"WAREHOUSE",Map.of()));
    }

    @Test void codecsRejectWrongTypesMissingFieldsAndUnknownAuthorityFields(){
        for(int defect=0;defect<7;defect++){
            var rows=FoodLivestockCustody.writeRosters(Map.of(SITE,herd(Map.of(FIRST,"minecraft:cow"))));
            var row=rows.getCompound(0);var member=row.getList("members",Tag.TAG_COMPOUND).getCompound(0);
            switch(defect){
                case 0->row.remove("members");
                case 1->row.putString("members","not a list");
                case 2->row.putInt("dimension",1);
                case 3->member.putString("uuid",FIRST.toString());
                case 4->member.putInt("species",1);
                case 5->row.putBoolean("adopt_unknown_bodies",true);
                case 6->member.putString("replacement_for",NEWBORN.toString());
            }
            assertThrows(IllegalArgumentException.class,()->FoodLivestockCustody.readRosters(rows),"defect "+defect);
        }
        var wrongElement=new ListTag();wrongElement.add(StringTag.valueOf("unproven"));
        assertThrows(IllegalArgumentException.class,()->FoodLivestockCustody.readRosters(wrongElement));
    }

    @Test void boundedRosterCountsAllMembersIncludingEscapedAndTentativeIdentities(){
        var members=new LinkedHashMap<UUID,String>();
        for(int i=0;i<FoodLivestockCustody.MAX_MEMBERS;i++)members.put(new UUID(0,100+i),"minecraft:cow");
        assertEquals(32,herd(members).members().size());members.put(NEWBORN,"minecraft:cow");
        assertThrows(IllegalArgumentException.class,()->herd(members));
        var sites=new LinkedHashMap<String,FoodLivestockCustody.Roster>();
        for(int i=0;i<=FoodLivestockCustody.MAX_SITES;i++)sites.put("district"+i+":livestock",herd(Map.of()));
        assertThrows(IllegalArgumentException.class,()->FoodLivestockCustody.writeRosters(sites));
    }

    @Test void originalSchemaOneFieldsAndInnerStateStayUnchangedWithoutRosterAuthority(){
        var owner=new FoodSavedData();var encoded=owner.save(new CompoundTag(),null);
        assertEquals(1,encoded.getInt("schema"));assertFalse(encoded.contains("livestock_rosters"));
        var decoded=FoodSavedData.load(encoded,null);
        assertTrue(decoded.healthy());var reopened=decoded.save(new CompoundTag(),null);
        assertEquals(JsonParser.parseString(new String(encoded.getByteArray("economy"),java.nio.charset.StandardCharsets.UTF_8)),
                JsonParser.parseString(new String(reopened.getByteArray("economy"),java.nio.charset.StandardCharsets.UTF_8)));
        var beforeFields=encoded.copy();beforeFields.remove("economy");var afterFields=reopened.copy();afterFields.remove("economy");
        assertEquals(beforeFields,afterFields);
        assertEquals(1,decoded.economy().toJson().get("schema").getAsInt());
    }

    @Test void actualPrimarySnapshotMustMatchAllOriginalBytesAndLiveStateAndDecodeHealthy(){
        var owner=pendingBirthOwner();owner.livestockRosters.clear();
        var expected=owner.save(new CompoundTag(),null);
        assertTrue(FoodLivestockCustody.matchesPrimarySnapshot(expected,expected.copy(),expected.copy(),null));
        assertFalse(FoodLivestockCustody.matchesPrimarySnapshot(expected,null,expected.copy(),null));
        for(int defect=0;defect<6;defect++){
            var changed=expected.copy();
            if(defect<3){
                var economy=JsonParser.parseString(new String(changed.getByteArray("economy"),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                var business=economy.getAsJsonObject("businesses").getAsJsonObject(SITE);
                if(defect==0)business.getAsJsonObject("stock").addProperty("minecraft:wheat",999);
                if(defect==1)business.getAsJsonObject("jobs").getAsJsonObject(BREEDING.id()).addProperty("readyAt",4001);
                if(defect==2)economy.addProperty("schema",2);
                changed.putByteArray("economy",economy.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }else if(defect==3)changed.putInt("schema",FoodSavedData.LIVESTOCK_SCHEMA);
            else if(defect==4)changed.put("livestock_rosters",FoodLivestockCustody.writeRosters(Map.of(SITE,herd(Map.of()))));
            else changed.putBoolean("enabled",true);
            assertFalse(FoodLivestockCustody.matchesPrimarySnapshot(expected,changed,expected,null),"stored defect "+defect);
            assertFalse(FoodLivestockCustody.matchesPrimarySnapshot(expected,expected,changed,null),"live defect "+defect);
        }
        var malformed=expected.copy();malformed.putInt("schema",99);
        assertFalse(FoodLivestockCustody.matchesPrimarySnapshot(malformed,malformed,malformed,null));
    }

    @Test void olderEnvelopeCannotSmuggleRosterAuthorityAndIncompleteNewEnvelopeQuarantines(){
        for(int version:List.of(1,2)){
            var tag=new FoodSavedData().save(new CompoundTag(),null);tag.putInt("schema",version);
            tag.put("livestock_rosters",FoodLivestockCustody.writeRosters(Map.of(SITE,herd(Map.of()))));
            var source=tag.copy();var loaded=FoodSavedData.load(tag,null);
            assertFalse(loaded.healthy());assertEquals(source,loaded.save(new CompoundTag(),null));
        }
        for(int defect=0;defect<3;defect++){
            var tag=new FoodSavedData().save(new CompoundTag(),null);tag.putInt("schema",FoodSavedData.LIVESTOCK_SCHEMA);
            if(defect==1)tag.put("livestock_rosters",new ListTag());
            if(defect==2)tag.put("livestock_rosters",FoodLivestockCustody.writeRosters(Map.of(SITE,herd(Map.of()))));
            var source=tag.copy();var loaded=FoodSavedData.load(tag,null);
            assertFalse(loaded.healthy());assertEquals(source,loaded.save(new CompoundTag(),null));
            assertFalse(loaded.hasLivestockRoster(SITE));assertNull(loaded.livestockRoster(SITE));
        }
    }

    private static final FoodEconomy.WorkGate HOLD=new FoodEconomy.WorkGate(){
        public boolean workAllowed(FoodEconomy.BusinessView business){return business.id().equals(SITE);}
        public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return true;}
        public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return false;}
        public boolean customerPresent(UUID who,String business){return false;}
        public boolean commitProduction(FoodEconomy.BusinessView business,FoodCatalog.Recipe recipe){return false;}
    };
    private static FoodSavedData pendingBirthOwner(){
        var owner=new FoodSavedData();owner.economy.bootstrap("roster",new FoodEconomy.Position(DIMENSION,0,64,0));
        owner.economy.tick(0,128,HOLD);
        assertEquals(4000,owner.economy.productionReservationReadyAt(SITE,BREEDING));
        owner.economy.tick(4000,128,HOLD);
        assertTrue(owner.economy.hasProductionReservation(SITE,BREEDING));
        owner.livestockRosters.put(SITE,herd(Map.of(FIRST,"minecraft:cow",NEWBORN,"minecraft:cow")));
        return owner;
    }

    @Test void snapshotDuringPendingBirthOmitsNewbornButPreservesLiveAdmissionAndCapacity(){
        var owner=pendingBirthOwner();
        assertTrue(FoodLivestockCustody.beginBirth(owner,SITE,BREEDING,List.of(NEWBORN)));
        assertTrue(owner.livestockRoster(SITE).owns(DIMENSION,NEWBORN,"minecraft:cow"));
        var snapshot=roundTrip(FoodLivestockCustody.snapshotRosters(owner));
        assertEquals(Set.of(FIRST),snapshot.get(SITE).members().keySet());
        assertEquals(Set.of(FIRST,NEWBORN),owner.livestockRoster(SITE).members().keySet());
        assertEquals(4000,owner.economy.productionReservationReadyAt(SITE,BREEDING));
        assertTrue(FoodLivestockCustody.pendingBirth(owner,SITE));
        assertFalse(FoodLivestockCustody.beginBirth(owner,SITE,BREEDING,List.of(new UUID(0,3))));
    }

    @Test void exactJobCompletionPublishesBirthAndDoesNotMistakeRecurringRecipeForOldReservation(){
        var owner=pendingBirthOwner();long original=owner.economy.productionReservationReadyAt(SITE,BREEDING);
        assertTrue(FoodLivestockCustody.beginBirth(owner,SITE,BREEDING,List.of(NEWBORN)));
        owner.economy.tick(4100,128,FoodEconomy.UNLOADED);
        assertNotEquals(original,owner.economy.productionReservationReadyAt(SITE,BREEDING));
        assertFalse(FoodLivestockCustody.pendingBirth(owner,SITE));
        assertEquals(Set.of(FIRST,NEWBORN),roundTrip(FoodLivestockCustody.snapshotRosters(owner)).get(SITE).members().keySet());
        for(long now=4200;now<=60_000&&owner.economy.productionReservationReadyAt(SITE,BREEDING)<0;now+=100)
            owner.economy.tick(now,128,FoodEconomy.UNLOADED);
        long later=owner.economy.productionReservationReadyAt(SITE,BREEDING);
        assertTrue(later>original,"A later job of the same recipe must have its own original reservation");
        assertTrue(FoodLivestockCustody.snapshotRosters(owner).get(SITE).members().containsKey(NEWBORN));
    }

    @Test void staleOrUnknownOriginalJobCannotCreateTentativeBirthAuthority(){
        var owner=new FoodSavedData();owner.livestockRosters.put(SITE,herd(Map.of(FIRST,"minecraft:cow")));
        assertFalse(FoodLivestockCustody.beginBirth(owner,SITE,BREEDING,List.of(NEWBORN)));
        assertFalse(FoodLivestockCustody.pendingBirth(owner,SITE));
        assertEquals(Set.of(FIRST),FoodLivestockCustody.snapshotRosters(owner).get(SITE).members().keySet());
    }
}

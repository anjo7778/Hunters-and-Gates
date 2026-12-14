package com.huntersandgates.country;

import com.google.gson.JsonParser;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Origin;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CountryWorldBindingTest {
    private static final Origin ORIGIN = new Origin(471170,-150613);

    private static CompoundTag fixture() {
        var config = CountryConfig.geographicDefaults("national").atOrigin(ORIGIN.x(), ORIGIN.z());
        var sites = CountryGeography.generate(9, config, new CountryGeography.Projection("mercator",30));
        return new CountrySavedData(new CountryState(9,config,sites)).save(new CompoundTag(),null);
    }

    private static void denied(CompoundTag tag, long seed, Optional<Origin> origin) {
        var untouched = tag.copy();
        var saved = CountrySavedData.loadForWorld(tag,null,seed,() -> origin);
        assertFalse(saved.healthy());
        assertFalse(saved.isDirty());
        assertThrows(IllegalStateException.class,saved::state);
        assertEquals(untouched,tag);
        tag.remove("schema");
        assertEquals(untouched,saved.save(new CompoundTag(),null));
    }

    @Test void originalProviderAndSeedAreBothRequiredBeforePublication() {
        var tag = fixture();
        var accepted = CountrySavedData.loadForWorld(tag,null,9,() -> Optional.of(ORIGIN));
        assertTrue(accepted.healthy());
        assertFalse(accepted.isDirty());
        assertEquals(9,accepted.state().seed());
        assertEquals(tag,accepted.save(new CompoundTag(),null));
        denied(tag.copy(),17,Optional.of(ORIGIN));
        denied(tag.copy(),9,Optional.empty());
        denied(tag.copy(),9,Optional.of(new Origin(ORIGIN.x()+1,ORIGIN.z())));
        denied(tag.copy(),9,Optional.of(new Origin(ORIGIN.x(),ORIGIN.z()-1)));
        var changed = JsonParser.parseString(new String(tag.getByteArray("state_json"), StandardCharsets.UTF_8)).getAsJsonObject();
        changed.addProperty("seed",17);
        tag.putByteArray("state_json",changed.toString().getBytes(StandardCharsets.UTF_8));
        denied(tag,9,Optional.of(ORIGIN));
    }

    @Test void doNotEraseUnknownGeographicDataOrDefaultMissingGeographicCoordinates() {
        var unknown = fixture();
        unknown.putString("later_data","preserve");
        denied(unknown,9,Optional.of(ORIGIN));
        for (String field : new String[]{"geography","projection","origin","country","state","config","bounds","policy","city"}) {
            var tag = fixture();
            var data = JsonParser.parseString(new String(tag.getByteArray("state_json"),StandardCharsets.UTF_8)).getAsJsonObject();
            var geo = data.getAsJsonArray("countries").get(0).getAsJsonObject().getAsJsonObject("geography");
            var region = data.getAsJsonArray("countries").get(0).getAsJsonObject();
            switch(field) {
                case "state" -> data.addProperty("later_data",1);
                case "config" -> data.getAsJsonObject("config").addProperty("later_data",2);
                case "country" -> region.addProperty("later_data",3);
                case "bounds", "policy" -> region.getAsJsonObject(field).addProperty("later_data",4);
                case "city" -> region.getAsJsonArray("cities").get(0).getAsJsonObject().addProperty("later_data",5);
                case "geography" -> geo.addProperty("later_data",7);
                case "projection" -> geo.getAsJsonObject("projection").addProperty("later_data",8);
                case "origin" -> {
                    data.getAsJsonObject("config").remove("originX");
                    data.getAsJsonObject("config").remove("originZ");
                }
            }
            tag.putByteArray("state_json",data.toString().getBytes(StandardCharsets.UTF_8));
            var result = CountrySavedData.load(tag,null);
            assertFalse(result.healthy());
            assertEquals(tag,result.save(new CompoundTag(),null));
        }
    }

    @Test void ambiguousIdentityNeverBecomesAValidCheckpointInEitherOrder() {
        String original = new String(fixture().getByteArray("state_json"), StandardCharsets.UTF_8);
        for (String key : new String[]{"seed", "originX", "worldScale"}) {
            String prefix = "\"" + key + "\":";
            int start = original.indexOf(prefix);
            assertTrue(start >= 0);
            int number = start + prefix.length();
            int end = number;
            while (end < original.length() && "0123456789.".indexOf(original.charAt(end)) >= 0) end++;
            assertTrue(end > number);
            String valid = original.substring(start, end);
            String escaped = "\"\\u00" + Integer.toHexString(key.charAt(0)) + key.substring(1) + "\":17";
            for (String replacement : new String[]{prefix+"17,"+valid, valid+","+prefix+"17",
                    escaped+","+valid, valid+","+valid}) {
                var tag = fixture();
                String text = original.substring(0,start) + replacement + original.substring(end);
                tag.putByteArray("state_json", text.getBytes(StandardCharsets.UTF_8));
                denied(tag,9,Optional.of(ORIGIN));
            }
        }
    }

    @Test void rejectTrailingOrUnboundedDocumentsWithoutLosingTheOriginal() {
        String original = new String(fixture().getByteArray("state_json"),StandardCharsets.UTF_8);
        for (String text : new String[]{original+"{}", original.replace("\"seed\":9","\"seed\":9e999999999"),
                "{\"ignored\":"+"[".repeat(50)+"0"+"]".repeat(50)+","+original.substring(1)}) {
            assertNotEquals(original,text);
            var tag = fixture();
            tag.putByteArray("state_json",text.getBytes(StandardCharsets.UTF_8));
            denied(tag,9,Optional.of(ORIGIN));
        }
    }

    @Test void oldNonGeographicSavesDoNotConsultTheNativeProvider() {
        var old = new CountrySavedData(new CountryState(9,CountryConfig.defaults())).save(new CompoundTag(),null);
        var loaded = CountrySavedData.loadForWorld(old,null,9,() -> fail("No geographic provider expected"));
        assertTrue(loaded.healthy());
        assertEquals(old,loaded.save(new CompoundTag(),null));
    }

    @Test void neverInstallReplacementCountriesOverOrphanedGeography(@TempDir Path dir) throws Exception {
        assertFalse(SaveCheckpointGuard.hasCountryDependents(dir));
        for(String name : new String[]{"physical_cities","road_network","modern_world","infrastructure",
                "road_construction","rail_infrastructure","waterway_survey","modern_generation_quarantine"}) {
            for(String suffix : new String[]{".dat",".dat_old"}) {
                Path folder = Files.createDirectory(dir.resolve(name+suffix));
                Path file = Files.writeString(folder.resolve("huntersgates_"+name+suffix),"existing");
                assertTrue(SaveCheckpointGuard.hasCountryDependents(folder));
                assertEquals("existing",Files.readString(file));
                try(var children = Files.list(folder)) {assertEquals(1,children.count());}
            }
        }
    }
}

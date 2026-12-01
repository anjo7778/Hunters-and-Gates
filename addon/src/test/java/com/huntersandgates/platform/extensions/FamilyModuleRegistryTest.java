package com.huntersandgates.platform.extensions;

import com.huntersandgates.platform.PowerCatalog;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FamilyModuleRegistryTest {
    @Test void theExtensionDiscriminatorIsAppendedWithoutChangingSavedLegacyOrdinals(){
        assertEquals(0,PowerCatalog.Operator.PROJECTILE.ordinal());assertEquals(26,PowerCatalog.Operator.BONE_FIELD.ordinal());
        assertEquals(27,PowerCatalog.Operator.FIELD.ordinal());assertEquals(28,PowerCatalog.Operator.FIELD_ACTION.ordinal());assertEquals(29,PowerCatalog.Operator.EXTENSION.ordinal());
    }
    @Test void limitsAreFiniteWithoutBootingMinecraft(){
        assertDoesNotThrow(()->new FamilyModule.Limits(1,9,200,24));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.Limits(0,9,200,24));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.Limits(5,9,200,24));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.Limits(1,65,200,24));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.Limits(1,9,1201,24));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.Limits(1,9,200,Double.NaN));
    }
    @Test void nativeMovementMetadataIsDefaultDeniedAndDoesNotGrantNpcMovement(){
        var ordinary=handler(false);var movement=handler(true);
        assertFalse(ordinary.nativeMovement());assertTrue(movement.nativeMovement());
        var step=extension("gravity:movement");
        assertFalse(movement.npcMayMove(null,step),"Fixture metadata never changes runtime native intent admission");
        assertFalse(movement.npcUseful(null,step),"Fixture metadata never admits an NPC action");
    }
    @Test void nativeMovementDescriptionIsScopedAndRequiresTheExtensionDiscriminator(){
        var module=new FamilyModule(){
            @Override public String familyId(){return "gravity";}
            @Override public void register(Registrar registrar){registrar.handler("movement",handler(true));registrar.handler("stationary",handler(false));}
        };
        var registry=FamilyModuleRegistry.create(List.of(module));
        assertTrue(registry.nativeMovement("gravity",extension("gravity:movement")));
        assertFalse(registry.nativeMovement("gravity",extension("gravity:stationary")));
        assertFalse(registry.nativeMovement("fire",extension("gravity:movement")));
        assertFalse(registry.nativeMovement("gravity",extension("gravity:missing")));
        assertFalse(registry.nativeMovement("gravity",null));
        assertFalse(registry.nativeMovement("gravity",new PowerCatalog.Step(PowerCatalog.Operator.BUFF,
                Map.of("handler",new JsonPrimitive("gravity:movement")))));
    }
    private static PowerCatalog.Step extension(String key){return new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of("handler",new JsonPrimitive(key)));}
    private static FamilyModule.Handler handler(boolean movement){return movement?new MetadataHandler(){
        @Override public boolean nativeMovement(){return true;}
    }:new MetadataHandler();}
    private static class MetadataHandler implements FamilyModule.Handler{
        @Override public Set<String> parameters(){return Set.of();}
        @Override public void validate(PowerCatalog.Step step){}
        @Override public boolean execute(FamilyExecution execution){throw new AssertionError("Metadata routing must not execute a handler");}
    }
}

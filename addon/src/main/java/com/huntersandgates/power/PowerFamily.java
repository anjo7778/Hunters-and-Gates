package com.huntersandgates.power;

import com.huntersandgates.platform.PowerCatalog;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Stable identifiers for the additional awakening families, independent of native hunter class. */
public final class PowerFamily {
    private static final Map<String,PowerFamily> INTERNED=new ConcurrentHashMap<>();
    public static final PowerFamily SANS=intern("sans","Sans");
    public static final PowerFamily LIGHTNING=intern("lightning","Lightning");
    public static final PowerFamily SPIRIT_ARSENAL=intern("spirit_arsenal","Spirit Arsenal");
    public static final PowerFamily KINETIC=intern("kinetic","Kinetic Absorption");

    private final String id;
    private final String displayName;

    private PowerFamily(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    /** Unknown saved identifiers are not silently converted into another family. */
    public static Optional<PowerFamily> fromId(String id) {
        var definition=PowerCatalog.get().families().get(id);
        return definition==null||!definition.enabled()?Optional.empty():Optional.of(intern(definition.id(),definition.name()));
    }
    private static PowerFamily intern(String id,String name) {return INTERNED.computeIfAbsent(id,key->new PowerFamily(key,name));}
    public static PowerFamily[] values() {return PowerCatalog.get().enabledFamilies().stream().map(f->intern(f.id(),f.name())).toArray(PowerFamily[]::new);}
    @Override public boolean equals(Object value) {return value instanceof PowerFamily other&&id.equals(other.id);}
    @Override public int hashCode() {return id.hashCode();}
}

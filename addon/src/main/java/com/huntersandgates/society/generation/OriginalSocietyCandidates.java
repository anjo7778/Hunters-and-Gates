package com.huntersandgates.society.generation;

import java.util.Objects;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.Domain;

/** Pure naming and biography candidates. Does not register entities or grant native progression. */
public final class OriginalSocietyCandidates {
    private static final String[] GIVEN = ("Ari Mira Rowan Elin Noa Lian Remy Talia Soren Anya Niko Iona "
            + "Elias Rhea Kian Mara Leon Yara Emil Selene Luca Naya Theo Lina Ren Aya Ilya Hana "
            + "Dario Rina Jonas Mei Enzo Nora Sacha Kaia Miko Liora Evan Asha Milan Zia Idris "
            + "Vera Anton Eira Ravi Tara Felix Imani Oren Alba Nils Sana Hugo Sia Rami Cora "
            + "Kaito Lila Asher Mina Teo Juno").split(" ");
    private static final String[] FAMILY_PREFIX = ("Alder Ash Bell Birch Briar Brook Cairn Cedar Clear Crest "
            + "Dale Dawn Elm Fair Fern Flint Glen Grove Hart Hazel Hill Iron Lake Lark Linden Moor "
            + "North Pine Reed Ridge Vale West").split(" ");
    private static final String[] FAMILY_SUFFIX = ("bank beck berry bridge brook burn by dale den field ford gate "
            + "hall haven hill holm land lea ley mere mill mont moss port ridge rock row shore stein vale ward wood").split(" ");
    private static final String[] GUILD_PREFIX = ("Amber Argent Ashen Azure Beacon Black Blue Bright Copper Crystal "
            + "Dawn Dusk Ember Emerald Frost Golden Granite Iron Jade Lucent Meridian Midnight North Obsidian "
            + "Onyx Pearl Quartz Scarlet Silver Solstice Verdant White").split(" ");
    private static final String[] GUILD_SUFFIX = ("Alliance Arch Banner Bastion Circle Coalition Company Covenant Crest "
            + "Dawn Division Fellowship Forge Front Guard Harbor Haven Horizon Lantern League Lodge Order Pact "
            + "Path Reach Shield Spire Star Union Vanguard Watch Wings").split(" ");
    public static final int PERSON_NAME_CAPACITY = 65536;
    public static final int GUILD_NAME_CAPACITY = 1024;

    public enum Ambition { PROTECT_OTHERS, SEEK_DISTINCTION, MASTER_A_CRAFT, BUILD_STABILITY, EXPLORE, SERVE_COMMUNITY }
    public record Person(String name, Ambition ambition) {
        public Person { Objects.requireNonNull(name); Objects.requireNonNull(ambition); }
    }

    private OriginalSocietyCandidates() {}

    /** Founding slot must be stable and unique within the native country/domain, not a mutable list index. */
    public static Person person(SocietyGenerationPlan plan, Domain domain, int country, long slot) {
        if (domain != Domain.HUNTER && domain != Domain.CIVILIAN)
            throw new IllegalArgumentException("Expected a person domain");
        int index = permute(plan, domain, country, slot, PERSON_NAME_CAPACITY);
        String name = GIVEN[index & 63] + " " + FAMILY_PREFIX[(index >>> 6) & 31] + FAMILY_SUFFIX[index >>> 11];
        Ambition ambition = Ambition.values()[plan.draw(domain, country, slot, "ambition", Ambition.values().length)];
        return new Person(name, ambition);
    }

    public static String guild(SocietyGenerationPlan plan, int country, long slot) {
        int index = permute(plan, Domain.GUILD, country, slot, GUILD_NAME_CAPACITY);
        return GUILD_PREFIX[index & 31] + " " + GUILD_SUFFIX[index >>> 5];
    }

    /** An odd multiplier permutes each power-of-two namespace without a collision retry loop. */
    private static int permute(SocietyGenerationPlan plan, Domain domain, int country, long slot, int capacity) {
        Objects.requireNonNull(plan);
        if (slot < 0 || slot >= capacity) throw new IllegalArgumentException("Founding naming namespace exhausted");
        int offset = plan.draw(domain, country, 0, "name_offset", capacity);
        int stride = 2 * plan.draw(domain, country, 0, "name_stride", capacity / 2) + 1;
        return (int) ((slot * stride + offset) & (capacity - 1));
    }
}

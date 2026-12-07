package com.huntersandgates.monster.intelligence.model;

import java.util.Locale;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.UUID;

/** Immutable behavioral dispositions. No field is a combat attribute or an RPG stat. */
public record CognitionTraits(int intelligence, int perception, int reaction, int memory,
        int adaptability, int creativity, int discipline, int courage, int selfPreservation,
        int leadership, int experience, int cooperation, Personality personality) {
    public enum Personality { CAUTIOUS, AGGRESSIVE, DISCIPLINED, CURIOUS, LOYAL, OPPORTUNISTIC }
    public enum Profile { MINDLESS, INSTINCTIVE, ANIMAL, CUNNING, HUMANLIKE, EXCEPTIONAL, GENIUS, TRANSCENDENT }
    public CognitionTraits {
        Objects.requireNonNull(personality);
        for(int value:new int[]{intelligence,perception,reaction,memory,adaptability,creativity,
                discipline,courage,selfPreservation,leadership,experience,cooperation})
            if(value<0 || value>100) throw new IllegalArgumentException("Behavioral trait outside 0..100");
    }
    public Profile profile() {
        return intelligence<8?Profile.MINDLESS:intelligence<20?Profile.INSTINCTIVE:
                intelligence<35?Profile.ANIMAL:intelligence<50?Profile.CUNNING:
                intelligence<65?Profile.HUMANLIKE:intelligence<80?Profile.EXCEPTIONAL:
                intelligence<93?Profile.GENIUS:Profile.TRANSCENDENT;
    }
    /** At least three ticks: neither intelligence nor difficulty creates an instant reaction. */
    public int reactionTicks(long learnedExposures) {
        int familiarity=(int)Math.min(2,Math.max(0,learnedExposures)/24);
        return Math.max(3,19-reaction/7-experience/25-familiarity);
    }
    /** Stable individual variation, based only on species and persistent identity. */
    public static CognitionTraits forSpecies(String species, UUID identity, boolean exceptional) {
        Objects.requireNonNull(species); Objects.requireNonNull(identity);
        int[] base=switch(species.toLowerCase(Locale.ROOT)) {
            case "goblin" -> new int[]{48,55,55,55,65,62,35,35,80,42,25,65};
            case "orc" -> new int[]{40,45,45,45,40,35,65,85,45,65,40,75};
            case "dragon" -> new int[]{72,80,50,85,65,65,70,90,70,70,65,35};
            case "demon" -> new int[]{70,65,70,75,80,75,55,80,65,65,50,45};
            case "insectoid" -> new int[]{25,75,80,35,35,20,90,75,30,25,15,95};
            case "fungal" -> new int[]{15,45,20,65,35,10,85,75,20,20,10,80};
            case "undead", "zombie", "skeleton" -> new int[]{16,40,35,35,20,10,80,95,10,20,20,45};
            case "beast", "spider", "wolf" -> new int[]{30,85,75,45,45,25,40,60,75,35,25,60};
            default -> new int[]{35,50,50,40,40,35,45,55,60,35,25,45};
        };
        long seed=identity.getMostSignificantBits()^Long.rotateLeft(identity.getLeastSignificantBits(),21)^species.toLowerCase(Locale.ROOT).hashCode();
        SplittableRandom random=new SplittableRandom(seed);
        for(int i=0;i<base.length;i++)base[i]=clamp(base[i]+random.nextInt(-9,10)+(exceptional && i!=8?12:0));
        Personality personality=Personality.values()[random.nextInt(Personality.values().length)];
        return new CognitionTraits(base[0],base[1],base[2],base[3],base[4],base[5],base[6],base[7],base[8],base[9],base[10],base[11],personality);
    }
    private static int clamp(int value) { return Math.max(0,Math.min(100,value)); }
}

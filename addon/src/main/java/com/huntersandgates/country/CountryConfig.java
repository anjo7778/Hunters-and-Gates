package com.huntersandgates.country;

/** Generation options are persisted once per world; editing a policy never rerolls geography. */
public record CountryConfig(int countryCount, int countrySize, int regionalCities, int originX, int originZ, SettlementLayout settlementLayout) {
    public enum SettlementLayout {
        LEGACY("Legacy sites",96,64), TOWNS("Towns",256,160), CITIES("Cities",512,320), LARGE_CITIES("Large cities",1024,640);
        private final String label;private final int capital,regional;
        SettlementLayout(String label,int capital,int regional){this.label=label;this.capital=capital;this.regional=regional;}
        public String label(){return label;}
        public boolean modern(){return this!=LEGACY;}
        public SettlementLayout nextModern(){return values()[ordinal()%3+1];}
    }
    /** Schema-one worlds and existing callers retain their exact zero-origin geometry. */
    public CountryConfig(int countryCount,int countrySize,int regionalCities){this(countryCount,countrySize,regionalCities,0,0);}
    public CountryConfig(int countryCount,int countrySize,int regionalCities,int originX,int originZ){this(countryCount,countrySize,regionalCities,originX,originZ,SettlementLayout.LEGACY);}
    public CountryConfig {
        if (countryCount < 1 || countryCount > 32 || countrySize < 1024 || countrySize > 65536
                || regionalCities < 0 || regionalCities > 8 || settlementLayout==null) throw new IllegalArgumentException("Invalid country generation options");
        int columns=(int)Math.ceil(Math.sqrt(countryCount)),rows=(countryCount+columns-1)/columns;
        long width=(long)columns*countrySize,depth=(long)rows*countrySize;
        long west=(long)originX-width/2,north=(long)originZ-depth/2;
        if(west< -2_000_000||north< -2_000_000||west+width>2_000_000||north+depth>2_000_000)
            throw new IllegalArgumentException("Requested countries exceed supported geographic bounds around this terrain origin");
    }
    public CountryConfig atOrigin(int x,int z){return new CountryConfig(countryCount,countrySize,regionalCities,x,z,settlementLayout);}
    public CountryConfig withLayout(SettlementLayout layout){return new CountryConfig(countryCount,countrySize,regionalCities,originX,originZ,layout);}
    /** Actual decoded world-type intent; numerical drafts survive switching generators. */
    public CountryConfig forNativeConstruction(boolean full){return full?(settlementLayout.modern()?this:withLayout(SettlementLayout.CITIES)):withLayout(SettlementLayout.LEGACY);}
    /** Sized cores fit the original country grid; existing infrastructure owners retain their own bounds. */
    public int cityRadius(boolean capital){
        if(!settlementLayout.modern())return capital?96:64;
        int wanted=capital?settlementLayout.capital:settlementLayout.regional;
        int jitter=Math.max(1,countrySize/64),gap=countrySize/3-2*jitter;
        int border=capital?countrySize/2-jitter-1:countrySize/6-jitter-1;
        int neighbors=regionalCities==0?border:capital?gap*3/5-1:gap*2/5-1;
        return Math.min(wanted,Math.min(border,neighbors));
    }
    /**
     * New worlds only. The eight-country control retains the previous geometry.
     * A committed creation draft takes precedence, even when its numbers happen
     * to match an older default. Saved configurations never use this method.
     */
    public static CountryConfig forCreation(CountryConfig draft, boolean fullNative) {
        if (draft != null) return draft.forNativeConstruction(fullNative);
        if (!fullNative || !Boolean.getBoolean("huntersgates.cityGeographicCandidate"))
            return defaults().forNativeConstruction(fullNative);
        return geographicDefaults(System.getProperty("huntersgates.cityGeographicPlan", "national"));
    }

    static CountryConfig geographicDefaults(String plan) {
        return switch (plan) {
            case "national" -> new CountryConfig(1, 4096, 4).forNativeConstruction(true);
            case "control" -> defaults().forNativeConstruction(true);
            default -> throw new IllegalArgumentException("Unknown geographic country plan: " + plan);
        };
    }

    public static CountryConfig defaults() { return new CountryConfig(8, 4096, 3); }
}

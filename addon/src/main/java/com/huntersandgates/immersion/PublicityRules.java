package com.huntersandgates.immersion;

/** Provisional fame thresholds over recent, verified, named public achievements only. */
public final class PublicityRules {
    public static final int WINDOW_DAYS = 30;
    public static final int MAX_FEATURES = 8;
    private PublicityRules() {}

    public record Counts(int raids,int rescues,int discoveries,int wins) {
        public Counts {
            if(raids<0||rescues<0||discoveries<0||wins<0
                    ||(long)raids+rescues+discoveries+wins>512)
                throw new IllegalArgumentException("Invalid public achievement counts");
        }
        public boolean notable(){return raids>=5||rescues>=2||discoveries>=3||wins>=1;}
        public int score(){return raids+3*rescues+2*discoveries+5*wins;}
        public String summary(){return raids+" clears | "+rescues+" rescues | "+discoveries+" discoveries | "+wins+" wins";}
    }

    public static boolean recent(long event,long now){
        return event>=0&&now>=event&&now-event<=WINDOW_DAYS;
    }
}

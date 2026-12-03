package com.huntersandgates.society.life;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Player-owned practical academy qualifications. Native recorded clears are the only exam credit. */
public final class PlayerAcademyProgress {
    public static final int MAX_STUDENTS=4096;
    public enum Course {
        FOUNDATION(1,"Field fundamentals"), ADVANCED(3,"Advanced field practice"), ELITE(5,"Elite field qualification");
        private final int clears;
        private final String title;
        Course(int clears,String title){this.clears=clears;this.title=title;}
        public int clears(){return clears;}
        public String title(){return title;}
    }
    public record Enrollment(int country,long started,long baseline){
        public Enrollment {
            if(country<0||country>=64||started<0||baseline<0)throw new IllegalArgumentException("Invalid academy enrollment");
        }
    }
    public record Certificate(Course course,int country,long started,long awarded,long baseline,long verifiedClears){
        public Certificate{
            Objects.requireNonNull(course);
            if(country<0||country>=64||started<0||awarded<started||baseline<0||verifiedClears<baseline
                    ||verifiedClears-baseline<course.clears())throw new IllegalArgumentException("Invalid academy certificate");
        }
    }
    public record Profile(long revision,List<Certificate> certificates,Enrollment enrollment){
        public static final Profile EMPTY=new Profile(0,List.of(),null);
        public Profile{
            certificates=List.copyOf(certificates);
            if(certificates.size()>Course.values().length||revision<2L*certificates.size()+(enrollment==null?0:1)
                    ||(revision&1L)!=(enrollment==null?0L:1L))throw new IllegalArgumentException("Invalid academy revision");
            long day=0,clears=0;
            for(int i=0;i<certificates.size();i++){
                var c=certificates.get(i);
                if(c.course().ordinal()!=i||c.started()<day||c.baseline()<clears)throw new IllegalArgumentException("Invalid academy certificate sequence");
                day=c.awarded();clears=c.verifiedClears();
            }
            if(enrollment!=null&&(certificates.size()==Course.values().length||enrollment.started()<day||enrollment.baseline()<clears))
                throw new IllegalArgumentException("Invalid next academy course");
        }
        public Course next(){return certificates.size()==Course.values().length?null:Course.values()[certificates.size()];}
        public int progress(long recordedClears){
            if(enrollment==null||recordedClears<enrollment.baseline())return 0;
            return (int)Math.min(next().clears(),recordedClears-enrollment.baseline());
        }
        public boolean ready(long recordedClears){return enrollment!=null&&progress(recordedClears)==next().clears();}
        public Profile enroll(int country,long cycle,long recordedClears){
            if(enrollment!=null||next()==null||revision>=Long.MAX_VALUE-1)return this;
            if(cycle<0||recordedClears<0)return this;
            if(!certificates.isEmpty()){
                var previous=certificates.getLast();
                if(cycle<previous.awarded()||recordedClears<previous.verifiedClears())return this;
            }
            return new Profile(revision+1,certificates,new Enrollment(country,cycle,recordedClears));
        }
        public Profile exam(int country,long cycle,long recordedClears){
            if(enrollment==null||country!=enrollment.country()||cycle<enrollment.started()||!ready(recordedClears)||revision==Long.MAX_VALUE)return this;
            var earned=new ArrayList<>(certificates);
            earned.add(new Certificate(next(),country,enrollment.started(),cycle,enrollment.baseline(),recordedClears));
            return new Profile(revision+1,earned,null);
        }
        public Profile withdraw(){
            return enrollment==null||revision==Long.MAX_VALUE?this:new Profile(revision+1,certificates,null);
        }
        /** Exact per-player optimistic action identity, distinct from native rank and policy revision. */
        public String target(){return "academy-course-"+revision;}
    }
    private PlayerAcademyProgress(){}
}

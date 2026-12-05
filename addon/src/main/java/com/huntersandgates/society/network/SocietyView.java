package com.huntersandgates.society.network;

import java.util.List;

/** Bounded projections; private progression is included only in an explicit owner inspection. */
public final class SocietyView {
    public static final int PAGE_SIZE = 20;
    public enum Page {
        OVERVIEW("Society"), HUNTERS("Hunters"), ACADEMY("Academies"), MARKET("Market"),
        SERVICES("Services"), ASSOCIATION("Association"), NEWS("News"), SETTINGS("Policies"),
        TOURNAMENTS("Tournaments");
        private final String label;
        Page(String label) { this.label = label; }
        public String label() { return label; }
    }
    public record Action(String verb, String label, String valueHint) {}
    /** Bounded presentation values, never an inventory stack, native NBT or a transaction entitlement. */
    public sealed interface Card permits Plain, ItemPreview, WorkProgress, QuotePreview, Provider, Dossier, Crisis, Bracket, GuildPanel, AcademyPanel, NewsArticle, IncidentOperationsView, ServiceContract, PlayerAcademy {}
    public record Plain() implements Card {}
    public record ItemPreview(String itemId,int count,int damage,int maxDamage,ItemMetadata metadata) implements Card {
        public ItemPreview(String itemId,int count,int damage,int maxDamage){
            this(itemId,count,damage,maxDamage,ItemMetadata.UNAVAILABLE);
        }
        public ItemPreview {
            java.util.Objects.requireNonNull(metadata);
            if(itemId==null||itemId.length()>192||!itemId.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")
                    ||count<1||count>1_000_000||damage<0||maxDamage<0||damage>maxDamage)
                throw new IllegalArgumentException("Invalid item preview");
        }
        public int remaining(){return maxDamage-damage;}
    }
    public record WorkProgress(int completed,int required) implements Card {
        public WorkProgress {
            if(required<1||required>30||completed<0||completed>required)
                throw new IllegalArgumentException("Invalid work progress");
        }
    }
    public record QuotePreview(long gold,int days,ItemPreview subject,ItemPreview offhand,boolean recipeOutput) implements Card {
        public QuotePreview {
            if(gold<0||gold>1_000_000_000_000L||days<1||days>30||recipeOutput&&offhand!=null)
                throw new IllegalArgumentException("Invalid quote preview");
        }
    }
    public record Provider(String profession) implements Card {
        public Provider {
            if(profession==null||profession.isBlank()||profession.length()>128)
                throw new IllegalArgumentException("Invalid provider profession");
        }
    }
    public enum ServiceKind { MANAGER, SPONSORSHIP, INSURANCE, SECURITY }
    public enum ServiceStatus { ACTIVE, COMPLETED, EXPIRED }
    /** Owner-only recorded contract terms; no financial entitlement, counterparty identity or private data. */
    public record ServiceContract(ServiceKind kind,ServiceStatus status,long endsCycle,long unusedRetainer) implements Card {
        public ServiceContract {
            java.util.Objects.requireNonNull(kind);java.util.Objects.requireNonNull(status);
            if(endsCycle<0||unusedRetainer<0)throw new IllegalArgumentException("Invalid service contract");
        }
    }
    /** Original effective learning rates, including the frozen base; no identity or activity receipts. */
    public record DisciplineInspection(int physicalPermille,int weaponTechniquePermille,
                                       int arcanePermille,int healingPermille,boolean active) {
        public DisciplineInspection {
            for(int rate:new int[]{physicalPermille,weaponTechniquePermille,arcanePermille,healingPermille})
                if(rate<1||rate>10_000)throw new IllegalArgumentException("Invalid discipline learning rate");
        }
    }
    /** Bounded owner inspection, separate from public Association registration. */
    public record EvolutionInspection(String level,String xp,String earnedLevels,String efficiency,
                                      String innateStrength,String combatStrength,boolean growthActive,
                                      DisciplineInspection disciplines) {
        public EvolutionInspection(String level,String xp,String earnedLevels,String efficiency,
                                   String innateStrength,String combatStrength,boolean growthActive) {
            this(level,xp,earnedLevels,efficiency,innateStrength,combatStrength,growthActive,null);
        }
        public EvolutionInspection {
            for(String value:new String[]{level,xp,earnedLevels,efficiency,innateStrength,combatStrength}) {
                boundedText(value,192);
                if(value.isBlank())throw new IllegalArgumentException("Missing evolution inspection value");
            }
            if(disciplines!=null&&disciplines.active()&&!growthActive)
                throw new IllegalArgumentException("Discipline learning cannot be active while native growth is paused");
        }
    }
    /** Public registration plus an optional server-authorized owner inspection. No raw profile NBT. */
    public record Dossier(String rank,boolean registered,String country,String license,String title,
                          long raids,long rescues,long discoveries,java.util.UUID presenceEntityId,
                          EvolutionInspection evolution) implements Card {
        public Dossier(String rank,boolean registered,String country,String license,String title,long raids,long rescues,long discoveries){
            this(rank,registered,country,license,title,raids,rescues,discoveries,null,null);
        }
        public Dossier(String rank,boolean registered,String country,String license,String title,long raids,long rescues,long discoveries,
                       java.util.UUID presenceEntityId){
            this(rank,registered,country,license,title,raids,rescues,discoveries,presenceEntityId,null);
        }
        public Dossier withEvolution(EvolutionInspection value){
            return new Dossier(rank,registered,country,license,title,raids,rescues,discoveries,presenceEntityId,value);
        }
        public Dossier {
            boundedText(rank,16);boundedText(country,128);boundedText(license,32);boundedText(title,80);
            if(raids<0||rescues<0||discoveries<0||(!registered&&
                    (!country.isEmpty()||!license.isEmpty()||!title.isEmpty()||raids!=0||rescues!=0||discoveries!=0||presenceEntityId!=null)))
                throw new IllegalArgumentException("Invalid public dossier");
        }
    }
    public static final int MAX_WITNESSED_MARKERS=64;
    public record WitnessRegion(int x,int z) {
        public WitnessRegion {
            if(Math.abs((long)x)>117_188||Math.abs((long)z)>117_188)throw new IllegalArgumentException("Invalid witnessed region");
        }
    }
    public enum CrisisPhase { BREACH, INFESTATION, EVACUATION, DISASTER, CONTAINMENT, RECLAMATION, RECOVERY, RESOLVED }
    /** Reported severity and witnessed places, never the hidden ecology census. */
    public record Crisis(CrisisPhase phase,int severity,int originX,int originZ,int witnessedAreas,
                         int confirmedLosses,int deployedHunters,long reportedDay,List<WitnessRegion> markers) implements Card {
        public Crisis {
            java.util.Objects.requireNonNull(phase);markers=List.copyOf(markers);
            if(severity<1||severity>6||Math.abs((long)originX)>30_000_000||Math.abs((long)originZ)>30_000_000
                    ||witnessedAreas<0||witnessedAreas>1024||confirmedLosses<0||deployedHunters<0||reportedDay<0
                    ||markers.size()!=Math.min(witnessedAreas,MAX_WITNESSED_MARKERS)
                    ||new java.util.HashSet<>(markers).size()!=markers.size())
                throw new IllegalArgumentException("Invalid public crisis report");
        }
    }
    public enum BracketStatus { ENROLLMENT, RUNNING, FINISHED, CANCELLED }
    public enum BoutResult { PENDING, KNOCKOUT, SURRENDER, RING_OUT, TIMEOUT, DISQUALIFICATION, BYE }
    /** Winner is a side (0 none, 1 first, 2 second), not a comparison of possibly anonymous names. */
    public record BracketBout(int round,int slot,String first,String second,int winner,BoutResult result,boolean contested) {
        public BracketBout {
            boundedText(first,64);boundedText(second,64);java.util.Objects.requireNonNull(result);
            boolean a=!first.isEmpty(),b=!second.isEmpty();
            if(round<0||round>4||slot<0||slot>=(16>>round)||winner<0||winner>2
                    ||winner==1&&!a||winner==2&&!b
                    ||result==BoutResult.PENDING&&(!a||!b||winner!=0||contested)
                    ||result==BoutResult.BYE&&(a&&b||contested||winner!=(a?1:b?2:0))
                    ||result!=BoutResult.PENDING&&result!=BoutResult.BYE&&(!a||!b)
                    ||winner==0&&result!=BoutResult.PENDING&&result!=BoutResult.BYE&&result!=BoutResult.TIMEOUT&&result!=BoutResult.DISQUALIFICATION)
                throw new IllegalArgumentException("Invalid public bout");
        }
        public String winnerName(){return winner==1?first:winner==2?second:"";}
        public boolean resolved(){return result!=BoutResult.PENDING;}
    }
    /** Actual server-created bouts only. Future rounds have no invented entrants or winners. */
    public record Bracket(BracketStatus status,String cap,int capacity,List<String> entrants,List<BracketBout> bouts,String champion) implements Card {
        public Bracket {
            java.util.Objects.requireNonNull(status);boundedText(cap,16);boundedText(champion,64);
            entrants=List.copyOf(entrants);bouts=List.copyOf(bouts);
            if(capacity<2||capacity>32||entrants.size()>capacity||bouts.size()>31
                    ||status==BracketStatus.ENROLLMENT&&!bouts.isEmpty()
                    ||(status==BracketStatus.RUNNING||status==BracketStatus.FINISHED)&&bouts.isEmpty()
                    ||status!=BracketStatus.FINISHED&&!champion.isEmpty())throw new IllegalArgumentException("Invalid public bracket");
            for(String name:entrants){boundedText(name,64);if(name.isEmpty())throw new IllegalArgumentException("Missing entrant name");}
            if(!bouts.isEmpty()){
                if(entrants.size()<2)throw new IllegalArgumentException("No bracket participants");
                int slots=Integer.highestOneBit(entrants.size()-1),rounds=Integer.numberOfTrailingZeros(slots)+1;
                var indexed=new java.util.HashMap<Integer,BracketBout>();
                for(var bout:bouts){
                    if(bout.round()>=rounds||bout.slot()>=(slots>>bout.round())||indexed.putIfAbsent(bout.round()*16+bout.slot(),bout)!=null)
                        throw new IllegalArgumentException("Duplicate or invalid bracket position");
                }
                int last=-1;
                for(int r=0;r<rounds;r++){
                    int count=0;for(int i=0;i<(slots>>r);i++)if(indexed.containsKey(r*16+i))count++;
                    if(count==0){if(r==0)throw new IllegalArgumentException("Missing first round");continue;}
                    if(r!=last+1||count!=(slots>>r))throw new IllegalArgumentException("Incomplete bracket round");
                    if(r>0)for(int i=0;i<count;i++){
                        var a=indexed.get((r-1)*16+i*2);var b=indexed.get((r-1)*16+i*2+1);var next=indexed.get(r*16+i);
                        if(!a.resolved()||!b.resolved()||!next.first().equals(a.winnerName())||!next.second().equals(b.winnerName()))
                            throw new IllegalArgumentException("Bracket advancement contradicts recorded result");
                    }
                    last=r;
                }
                if(status==BracketStatus.FINISHED){
                    var finalBout=indexed.get((rounds-1)*16);
                    if(finalBout==null||!finalBout.resolved()||!champion.equals(finalBout.winnerName()))throw new IllegalArgumentException("Invalid final result");
                }
            }else if(!champion.isEmpty())throw new IllegalArgumentException("Champion without bracket");
        }
        public int rounds(){return bouts.isEmpty()?0:Integer.numberOfTrailingZeros(Integer.highestOneBit(entrants.size()-1))+1;}
        public int slots(int round){return round<0||round>=rounds()?0:Integer.highestOneBit(entrants.size()-1)>>round;}
        public BracketBout bout(int round,int slot){return bouts.stream().filter(b->b.round()==round&&b.slot()==slot).findFirst().orElse(null);}
    }
    public record GuildMember(String name,String rank,String grade,String managementTarget) {
        public GuildMember(String name,String rank,String grade){this(name,rank,grade,"");}
        public GuildMember {
            boundedText(name,80);boundedText(rank,16);boundedText(grade,32);boundedText(managementTarget,36);
            if(!managementTarget.isEmpty()&&(!managementTarget.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
                    ||!java.util.Set.of("MEMBER","OFFICER","VICE_MASTER").contains(grade)))
                throw new IllegalArgumentException("Invalid guild management identity");
        }
    }
    public record GuildRegion(int country,String name,String relation,boolean travel,boolean emergency,boolean office,boolean mayOpen){
        public GuildRegion{
            boundedText(name,128);boundedText(relation,32);
            if(country<0||country>=32||name.isBlank()||relation.isBlank()||mayOpen&&(!travel||office))
                throw new IllegalArgumentException("Invalid guild regional status");
        }
    }
    /** Owner-only native aggregates, not a financial entitlement or new logistics simulation. */
    public record GuildAdministration(int home,String homeName,int roster,int target,int teams,int available,int recovering,int committed,
                                      long dailySalary,long officeUpkeep,List<GuildRegion> regions){
        public GuildAdministration {
            boundedText(homeName,128);regions=List.copyOf(regions);
            if(home< -1||home>=32||roster<0||roster>50||target< -1||target>50||teams<0||teams>10000
                    ||available<0||recovering<0||committed<0||(long)available+recovering+committed>roster
                    ||dailySalary<0||officeUpkeep<0||officeUpkeep>75||regions.size()>31
                    ||home<0&&(!homeName.isEmpty()||!regions.isEmpty())||home>=0&&homeName.isBlank()
                    ||regions.stream().anyMatch(r->r.country()==home)
                    ||regions.stream().map(GuildRegion::country).distinct().count()!=regions.size())
                throw new IllegalArgumentException("Invalid owner guild administration view");
        }
    }
    public record GuildOffice(int country,String name,boolean funded,String lastRecruitment,boolean mayClose) {
        public GuildOffice {boundedText(name,128);boundedText(lastRecruitment,256);if(country<0||country>31)throw new IllegalArgumentException("Invalid office country");}
    }
    /** Treasury and management grades are exclusively projected to the actual native guild owner. */
    public record GuildPanel(String leader,String politics,boolean owner,long treasury,List<GuildMember> members,List<GuildOffice> offices,
                             GuildAdministration administration) implements Card {
        public GuildPanel(String leader,String politics,boolean owner,long treasury,List<GuildMember> members,List<GuildOffice> offices){
            this(leader,politics,owner,treasury,members,offices,null);
        }
        public GuildPanel {
            boundedText(leader,160);boundedText(politics,256);members=List.copyOf(members);offices=List.copyOf(offices);
            if(members.size()>50||offices.size()>3||(owner?treasury<0:treasury!=-1)
                    ||!owner&&(administration!=null||members.stream().anyMatch(m->!m.grade().isEmpty()||!m.managementTarget().isEmpty())||offices.stream().anyMatch(GuildOffice::mayClose))
                    ||members.stream().filter(m->!m.managementTarget().isEmpty()).map(GuildMember::managementTarget).distinct().count()
                        !=members.stream().filter(m->!m.managementTarget().isEmpty()).count()
                    ||offices.stream().map(GuildOffice::country).distinct().count()!=offices.size())throw new IllegalArgumentException("Invalid guild view");
        }
    }
    /** Published instructors only. A native assignment target is projected exclusively to the world owner. */
    public record AcademyInstructor(String name,String specialty,String assignmentTarget) {
        public AcademyInstructor {
            boundedText(name,80);boundedText(specialty,32);boundedText(assignmentTarget,36);
            if(name.isBlank()||specialty.isBlank()||!assignmentTarget.isEmpty()&&
                    !assignmentTarget.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
                throw new IllegalArgumentException("Invalid academy instructor");
        }
    }
    public record AcademyPanel(int country,String region,int students,int completedLessons,boolean canAssign,
                               List<AcademyInstructor> instructors) implements Card {
        public AcademyPanel {
            boundedText(region,128);instructors=List.copyOf(instructors);
            if(country<0||country>63||students<0||students>16_384||completedLessons<0||instructors.size()>32
                    ||!canAssign&&instructors.stream().anyMatch(i->!i.assignmentTarget().isEmpty())
                    ||instructors.stream().filter(i->!i.assignmentTarget().isEmpty()).map(AcademyInstructor::assignmentTarget).distinct().count()
                    !=instructors.stream().filter(i->!i.assignmentTarget().isEmpty()).count())
                throw new IllegalArgumentException("Invalid academy projection");
        }
        public String target(AcademyInstructor instructor){
            if(!canAssign||instructor.assignmentTarget().isEmpty()||!instructors.contains(instructor))
                throw new IllegalArgumentException("Instructor is not an authorized selection");
            return country+"/"+instructor.assignmentTarget();
        }
    }
    public record AcademicCertificate(int country,long awarded){
        public AcademicCertificate{if(country<0||country>=64||awarded<0)throw new IllegalArgumentException("Invalid academic certificate");}
    }
    /** Personal course snapshot: no native rank grant, private instructor state or clear receipt identities. */
    public record PlayerAcademy(int country,boolean enrolled,int progress,long started,List<AcademicCertificate> certificates) implements Card {
        public PlayerAcademy{
            certificates=List.copyOf(certificates);
            int count=certificates.size();
            if(country< -1||country>=64||count>3||progress<0||progress>(count==0?1:count==1?3:count==2?5:0)
                    ||enrolled&&(country<0||count==3||started<0)
                    ||!enrolled&&(progress!=0||started!=-1))throw new IllegalArgumentException("Invalid player academy view");
            long previous=0;
            for(var certificate:certificates){
                if(certificate.awarded()<previous)throw new IllegalArgumentException("Invalid certificate chronology");
                previous=certificate.awarded();
            }
            if(enrolled&&started<previous)throw new IllegalArgumentException("Invalid enrollment chronology");
        }
        public int required(){return switch(certificates.size()){case 0->1;case 1->3;case 2->5;default->0;};}
        public String nextCourse(){return switch(certificates.size()){case 0->"Field fundamentals";case 1->"Advanced field practice";case 2->"Elite field qualification";default->"All qualifications earned";};}
        public boolean ready(){return enrolled&&progress==required();}
    }
    public enum ArticleKind { REPORT, MEMORIAL }
    /** Original published wording, not a generated report or a current disclosure grant. */
    public record NewsArticle(ArticleKind kind,String topic,String country,long day,boolean anonymous,boolean verified,String body) implements Card {
        public NewsArticle {
            java.util.Objects.requireNonNull(kind);boundedText(topic,48);boundedText(country,128);boundedText(body,256);
            if(day<0||topic.isBlank()||kind==ArticleKind.MEMORIAL&&verified)
                throw new IllegalArgumentException("Invalid published article");
        }
    }
    private static void boundedText(String value,int max){
        if(value==null||value.length()>max)throw new IllegalArgumentException("Invalid public card text");
    }
    public record Row(String id, String title, List<String> lines, List<Action> actions,Card card) {
        public Row { lines=List.copyOf(lines);actions=List.copyOf(actions);java.util.Objects.requireNonNull(card); }
        public Row(String id,String title,List<String> lines,List<Action> actions){this(id,title,lines,actions,new Plain());}
        public Row withCard(Card detail){return new Row(id,title,lines,actions,detail);}
    }
    public record Snapshot(Page page, int offset, int total, long revision, long cycle, boolean healthy,
                           boolean canEdit, String status, String message, List<Row> rows) {
        public Snapshot { rows = List.copyOf(rows); }
    }
    private SocietyView() {}
}

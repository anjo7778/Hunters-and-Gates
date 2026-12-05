function checkRiderPrefix(I,G){
const expected={"baseHelper":{"size_bytes":22702,"sha256":"fa5e90575199d32c9ae9ae24499e560b94d0d269bacad3ec7bd7c18a973a018e","git_blob":"70588b5b9351d49b1c4da0ca257b5d70f1d1315f"},"baseTransit":{"size_bytes":163071,"sha256":"3919c5861bfc8205a6bc6c3210eaece908e7470eb140f88a11c49d4e112f9f7e","git_blob":"48c24b1671b01ea92fdc3a420f92bc0c83766e48"},"helper":{"size_bytes":31775,"sha256":"a016d74a09f5e541f18662be8fa711fcc802e31511873f4651ea7c851dc145e0","git_blob":"5ec8fcef1238577d08e899420fa7e8dca94e80b6"},"transit":{"size_bytes":165831,"sha256":"75d977f839521752c374be3a3ccb4b37cc12f62ab852af640d60315ebd33af36","git_blob":"f14036dea84663e9c38dd83cbbaea23a77581dd4"},"derivation":{"size_bytes":33632,"sha256":"986ea9cfc08fe996f9218903ecca9efc53b63e49b38d1e3d28a8cea03de74de8","git_blob":"2ca281d1797d5657896eed7c032b1adbefd5e5a1"},"projection":{"size_bytes":376493,"sha256":"b11ff7b9bb36f3ea9bcd49cc7e3ee8b723a7aa95179e3d5addd47e8abc927450","git_blob":"2539c0d898de29dbcef996456dddf6360d5853fe"},"projectionScript":{"size_bytes":6274,"sha256":"0c8a7ce2f73261c86a688382f30060a831ec4a2214c6ba2241cc760d8de1011a","git_blob":"97399be7f41235f96d0c348fa6a48738b4596e8b"},"priorProjection":{"size_bytes":141238,"sha256":"a46fbdf97b2f6833d463e82ee8242d6ce7628989581a4693f702b2d80ea24304","git_blob":"82e7dfd07a65ba33d8023e74e77881fd35d0f715"},"threadOriginal":{"size_bytes":22325,"sha256":"fc0e2287304eb44852cd5c8aee30912881e29e8001cb75bee0227d5ed4687f52","git_blob":"2df0418a150d7c4fb1a154fd1a015adc22fca466"},"threadDerivation":{"size_bytes":2374,"sha256":"7f885b0af467c6d428a82683118971641b3a8d514290bef1e8a73e02ad28a7b3","git_blob":"1ceea2a3c9c414dbd4595ec093d66093115fc350"}},checks=[];
const ck=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
function extractJava(source,marker){
const at=source.indexOf(marker);if(at<0||source.indexOf(marker,at+1)>=0)throw Error("method marker "+marker);
const open=source.indexOf("{",at);let depth=0,quote=null,line=false,block=false;
for(let i=open;i<source.length;i++){const c=source[i],n=source[i+1];
if(line){if(c==="\n")line=false;continue;}
if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}
if(quote){if(c==="\\"){i++;continue;}if(c===quote)quote=null;continue;}
if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}
if(c==='"'||c==="'"){quote=c;continue;}
if(c==="{")depth++;if(c==="}"&&--depth===0)return source.slice(at,i+1);
}throw Error("unclosed method");}
function normalizeOriginalRider(candidate,original){
const P="RailBoardingControllerObservation.";
function endParen(s,at){let depth=0;for(let i=at;i<s.length;i++){if(s[i]==="(")depth++;else if(s[i]===")"&&--depth===0)return i;}throw Error("unbalanced");}
function args(s){const a=[];let at=0,d=0;for(let i=0;i<s.length;i++){if("([{".includes(s[i]))d++;if(")]}".includes(s[i]))d--;if(s[i]===","&&d===0){a.push(s.slice(at,i));at=i+1;}}a.push(s.slice(at));return a;}
function stripOuter(s){s=s.trim();while(s.startsWith("(")&&endParen(s,0)===s.length-1)s=s.slice(1,-1).trim();return s;}
function terms(s){const a=[];let at=0,d=0;for(let i=0;i<s.length-1;i++){if(s[i]==="(")d++;else if(s[i]===")")d--;else if(s[i]==="|"&&s[i+1]==="|"&&d===0){a.push(stripOuter(s.slice(at,i)).replace(/\s/g,""));at=i+2;i++;}}a.push(stripOuter(s.slice(at)).replace(/\s/g,""));return a;}
let s=candidate;
s=s.replace(",RailBoardingControllerObservation.Frame frame)"," )").replace("Leg leg )","Leg leg)");
s=s.replace("        var trace="+P+"riderBegin(railControllerObservation,frame);\n        boolean returned=false;\n        try{\n","");
s=s.replace("        returned=true;\n        }finally{"+P+"riderEnd(trace,returned);}\n","");
let returnCount=0;s=s.replace(/\{returned=RailBoardingControllerObservation\.riderReturn\(trace,(\d+)\);return;\}/g,(_,n)=>{returnCount++;return "return;";});
if(returnCount!==13)throw Error("outer return count");
for(const line of ["riderAttempt(trace,0);","riderTest(trace,0,riding==null);","riderAttempt(trace,4);","riderTest(trace,4,local==null);","riderFinite(trace);","riderForward(trace);"])s=s.replace("        "+P+line+"\n","");
s=s.replace(/RailBoardingControllerObservation\.riderAttempt\(trace,[1-7]\)&&/g,"");
for(const method of ["riderTest","riderCar","riderNumber","riderRequested","riderVehicle","riderArgument"]){
const m=P+method+"(";for(let at=s.lastIndexOf(m);at>=0;at=s.lastIndexOf(m)){const po=at+m.length-1,e=endParen(s,po),aa=args(s.slice(po+1,e));if(aa[0]!=="trace")throw Error("tap owner");s=s.slice(0,at)+aa[aa.length-1]+s.slice(e+1);}
}
const proofs=[];
for(const marker of ["if(riding==null","Vec3 local=riding.right().left();"]){
let ao=original.indexOf(marker),ac=s.indexOf(marker);if(ao<0||ac<0)throw Error("guard marker");
if(marker.startsWith("Vec3")){ao=original.indexOf("if(",ao);ac=s.indexOf("if(",ac);}
const po=original.indexOf("(",ao),pc=s.indexOf("(",ac),eo=endParen(original,po),ec=endParen(s,pc);
const before=original.slice(po+1,eo),after=s.slice(pc+1,ec);
if(JSON.stringify(terms(before))!==JSON.stringify(terms(after)))throw Error("original guard operand order changed");
proofs.push({marker,original_terms:terms(before),candidate_terms:terms(after)});
s=s.slice(0,pc+1)+before+s.slice(ec);
}
return {source:s,outer_returns:returnCount,guards:proofs,whole_original_equal:s===original};
}
for(const [k,id]of Object.entries(expected))ck("complete_input_"+k,JSON.stringify(G.identity(I[k]))===JSON.stringify(id));
const d=JSON.parse(I.derivation);ck("two_files",d.files.length===2);let spans=0;
for(const f of d.files){
 const helper=f.path.endsWith("RailBoardingControllerObservation.java"),b=helper?I.baseHelper:I.baseTransit,c=helper?I.helper:I.transit;
 ck("base_"+f.path,G.identity(b).git_blob===f.before.git_blob);ck("candidate_"+f.path,G.identity(c).git_blob===f.after.git_blob);
 let a=b;for(const e of f.edits){ck("forward_"+spans,a.slice(e.at,e.at+e.before.length)===e.before);a=a.slice(0,e.at)+e.after+a.slice(e.at+e.before.length);spans++;}
 ck("whole_forward_"+f.path,a===c);let r=c;
 for(const [i,e]of [...f.edits].reverse().entries()){ck("reverse_"+f.path+"_"+i,r.slice(e.at,e.at+e.after.length)===e.after);r=r.slice(0,e.at)+e.before+r.slice(e.at+e.after.length);}
 ck("whole_reverse_"+f.path,r===b);
}
ck("25_spans",spans===25);
for(const m of ["    private RailBoardingControllerObservation(","    static RailBoardingControllerObservation create(","    static void step(","    private boolean current(","    private static boolean admitted(","    private Context find(","    private Context admit(","    private Scope scope(","    private Context accepts(","    static Frame begin(","    static void failed(","    static Object text(","    static Object number(","    private static Object freeze(","    private static List<Object> immutable(","    private static List<String> fragments(","    static Scope postureScope(","    static Map<String,Object> posture(","    static void close(","    static void appendFrozen(","    private long inc(","    private void error(","    private void changed("])ck("protected_"+m.trim(),extractJava(I.baseHelper,m)===extractJava(I.helper,m));
const oldRider=extractJava(I.baseTransit,"    private void continueRailRiderInput("),newRider=extractJava(I.transit,"    private void continueRailRiderInput("),normal=normalizeOriginalRider(newRider,oldRider);
ck("whole4930_original_rider_after_transparent_taps",normal.whole_original_equal&&G.identity(oldRider).size_bytes===4930);
ck("13_outer_returns",normal.outer_returns===13);
const oldWalk=extractJava(I.baseTransit,"    private boolean walkIntoVehicle(");
let newWalk=extractJava(I.transit,"    private boolean walkIntoVehicle(");
for(const label of ["carry_existing_completed_frame_to_original_continue","pass_scalar_token_only_at_original_call"]){
const e=d.files[1].edits.find(x=>x.label===label);ck("walk_added_bridge_"+label,newWalk.includes(e.after.trimEnd()));newWalk=newWalk.replace(e.after.trimEnd(),e.before.trimEnd());}
ck("whole_original_walk_after_two_observer_bridges",newWalk===oldWalk);
const oldObserve=extractJava(I.baseTransit,"    private void observeRailController(");
let newObserve=extractJava(I.transit,"    private RailBoardingControllerObservation.Frame observeRailController(");
newObserve=newObserve.replace("private RailBoardingControllerObservation.Frame observeRailController(","private void observeRailController(")
.replace("if(railControllerObservation==null)return null;","if(railControllerObservation==null)return;")
.replace("if(frame==null)return null;","if(frame==null)return;")
.replace("\n            return frame;","").replace("\n        return null;\n    }","\n    }");
ck("whole_original_scalar_capture_after_return_token_only",newObserve===oldObserve);
ck("frame_complete_marker_only",extractJava(I.helper,"    static void complete(").replace("\n            frame.completed=true;","")===extractJava(I.baseHelper,"    static void complete("));
let snapshot=extractJava(I.helper,"    private Map<String,Object> snapshot(");
snapshot=snapshot.replace(/^        out.put\("rider_(?:prefix_schema|prefix_encoding|return_sites|stage_sites)".*\n/gm,"")
.replace('data.put("role_ids",roleIds);data.put("rows",rows);data.put("rider_input_prefix",riderPrefix(context.riderPrefix));all.add(data);','data.put("role_ids",roleIds);data.put("rows",rows);all.add(data);');
ck("whole_existing_snapshot_preserved_after_additive_prefix",snapshot===extractJava(I.baseHelper,"    private Map<String,Object> snapshot("));
for(const m of ["riderTest","riderRequested","riderCar","riderNumber"]){
const body=extractJava(I.helper,"    static "+({riderTest:"boolean",riderRequested:"long",riderCar:"int",riderNumber:"double"}[m])+" "+m+"(");
ck("identity_"+m,body.endsWith("        return value;\n    }")&&body.includes("catch(Throwable"));
}
for(const m of ["riderAttempt","riderReturn"])ck("always_true_"+m,extractJava(I.helper,"    static boolean "+m+"(").endsWith("        return true;\n    }"));
ck("single_offset_query",(newRider.match(/getRidingVehicleCarNumberAndOffset\(/g)||[]).length===1);
ck("original_argument_tapped_exactly",newRider.includes("getRidingVehicleCarNumberAndOffset(RailBoardingControllerObservation.riderRequested(trace,leg.vehicle))"));
ck("one_original_leftInt",(newRider.match(/riding.leftInt\(\)/g)||[]).length===1);
ck("three_original_right_calls",(newRider.match(/riding.right\(\)/g)||[]).length===3);
ck("two_original_pair_left_calls",(newRider.match(/riding.right\(\).left\(\)/g)||[]).length===2);
const begin=extractJava(I.helper,"    static RiderTrace riderBegin("),finish=extractJava(I.helper,"    private static void riderFinish(");
ck("normal_completed_true_frame_only",begin.includes('!frame.completed||!"local_check".equals(frame.point)||!frame.evaluated||!frame.result'));
ck("scope_and_existing_first_local_true",begin.includes("observation.accepts(frame.scope)")&&begin.includes("context==null||context.roles[1]==null"));
ck("first_local_row_identity",begin.includes("new RiderPrefix(context.roles[1].id)"));
ck("per_context_existing_capture_bound",begin.includes("prefix.entries>=MAX_CAPTURE||prefix.incomplete!=0"));
ck("inflight_set_before_original",begin.includes("prefix.entries++;prefix.incomplete++;"));
ck("same_call_prior_query_scalar",begin.includes("frame.requested"));
ck("post_forward_excluded",begin.includes("if(prefix.frozen)return null;"));
ck("finish_once_bound_scope",finish.includes("if(trace.committed)return;")&&finish.includes("context==null||context.riderPrefix!=trace.prefix"));
ck("finish_catches_observer_errors",finish.includes("catch(Throwable error){try{observation.error(error);}catch(Throwable ignored){}}"));
ck("null_return_argument_partition",finish.includes("(trace.normal&1)!=0&&(trace.truth&1)!=0&&trace.requestedObserved")&&finish.includes("trace.requested==0?0:trace.requested==trace.priorRequested?1:2"));
ck("forward_freezes_incomplete",finish.includes("if(forward){prefix.frozen=true;prefix.firstForward=prefix.lastPoint;}\n            else{\n                prefix.incomplete--;"));
ck("normal_and_abrupt_separate",finish.includes("if(!returned)prefix.abrupt++;")&&finish.includes("prefix.returns[trace.reason-1]++"));
ck("forward_after_original_increment",newRider.includes("mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(false);leg.railRiderInputRequests++;\n        RailBoardingControllerObservation.riderForward(trace);"));
ck("original_finally_only_observer",newRider.includes("}finally{RailBoardingControllerObservation.riderEnd(trace,returned);}"));
ck("no_new_import",I.helper.slice(0,I.helper.indexOf("/**"))===I.baseHelper.slice(0,I.baseHelper.indexOf("/**")));
ck("context_has_one_prefix_no_history",I.helper.includes("RiderPrefix riderPrefix;")&&I.helper.includes("final int[] returns=new int[13],nullRequests=new int[3];")&&I.helper.includes("final int[][] stages=new int[8][3];"));
ck("primitive_trace_only",I.helper.includes("final double[] xyz=new double[3];")&&!extractJava(I.helper,"    static final class RiderTrace ").includes("net.minecraft"));
ck("source_caps_unchanged",I.helper.includes("MAX_CONTEXTS=4,MAX_ROWS=6,MAX_CAPTURE=131072")&&I.helper.includes("MAX_BYTES=65536,MAX_LINE=512,TEXT_LIMIT=48,MODEL_LIMIT=128"));
const projection=(eval("("+I.projectionScript+")"))(I.helper,I.priorProjection,G);
ck("whole_projection_replay",JSON.stringify(projection,null,2)+"\n"===I.projection);
ck("entire24_rows_four_contexts",projection.cases[0].existing_role_rows===24&&projection.cases[0].context_count===4);
ck("full_projected_width",projection.cases[0].actual_parent_added_bytes===65437&&projection.cases[0].bound.bytes===65459&&projection.cases[0].bound.line===364);
ck("fixed_budget_retained",projection.limits.component_bytes===65536&&projection.limits.parent_line_utf16===512);
ck("escaping_refuses",projection.cases[4].allowed===false&&projection.cases[4].actual_parent_added_bytes===444);
return {schema:1,kind:"independent_rider_prefix_source_preservation_and_bound_proof",checks_passed:checks.length,checks,inputs:expected,indexed_spans:spans,protected_complete_helper_definitions:23,original_rider_method:G.identity(oldRider),normalization_guards:normal.guards,projection_identity:G.identity(I.projection),projection_cases:projection.cases.map(({name,allowed,bound,actual_parent_added_bytes})=>({name,allowed,bound,actual_parent_added_bytes})),runtime:false,report_parser_invocation:false,source_unchanged:true};
}

function(helper,G){
    const assert=(v,m)=>{if(!v)throw Error(m);};
    const gson=(v,pretty)=>JSON.stringify(v,null,pretty?2:undefined).replace(/[<>&='\u2028\u2029]/g,c=>"\\u"+c.charCodeAt(0).toString(16).padStart(4,"0"));
    const bytes=s=>G.utf8(s).length;
    const metric=s=>({bytes:bytes(s),lines:s.split("\n").length,max_line_utf16:Math.max(...s.split("\n").map(v=>v.length))});
    const cut=(s,max)=>{let n=Math.min(s.length,max);if(n&&n<s.length&&/[\uD800-\uDBFF]/.test(s[n-1])&&/[\uDC00-\uDFFF]/.test(s[n]))n--;return [s.slice(0,n),String(s.length-n)];};
    const fragments=s=>{const p=[];for(let at=0;at<s.length;){assert(p.length<32,"fragment count");let end=Math.min(s.length,at+256);if(end<s.length&&/[\uD800-\uDBFF]/.test(s[end-1])&&/[\uDC00-\uDFFF]/.test(s[end]))end--;p.push(s.slice(at,end));at=end;}return p;};
    const body=helper.slice(helper.indexOf("private Map<String,Object> snapshot(){"),helper.indexOf("    private void changed(){"));
    const puts=[...body.matchAll(/out\.put\("([^"]+)",([\s\S]*?)\);/g)].map(m=>[m[1],m[2].trim()]);
    const constants={MAX_CONTEXTS:4,MAX_ROWS:6,MAX_CAPTURE:131072,MAX_BYTES:65536,MAX_LINE:512,TEXT_LIMIT:48,MODEL_LIMIT:128,FRAGMENT_UNITS:256,MAX_FRAGMENTS:32};
    const long="-9223372036854775808",int="-2147483648";
    const keys=[["international_train",1],["return_train",1],["metro_transfer",1],["metro_transfer",2]];
    const makeRow=(id,n,model,nonfinite=false)=>{
        const v=()=>[n,n,n],box=()=>[n,n,n,n,n,n],support=()=>[[int,int,int],box(),v()];
        const m=cut(model,128),door=()=>[long,m,int,box(),v()];
        const state=[[int,int,v(),v(),v(),long,true,true],support(),[long,m],door(),door(),[true,true],
            [int,true,true,true,v(),support(),door(),true],[true,int],[true,true,true],[long,long,long,[long,"0"]]];
        const row=[String(id),long,long,"selected_null_before_clear",true,long,true,true,m[1]==="0",!nonfinite,state];
        const encoded=gson(row,false),parts=fragments(encoded);
        assert(parts.join("")===encoded,"complete fragment concatenation");
        assert(JSON.stringify(JSON.parse(parts.join("")))===JSON.stringify(row),"exact decoded row");
        assert(parts.every(v=>v.length<=256),"fragment UTF16 cap");
        return {row,encoded,parts,entry:[String(id),parts]};
    };
    function snapshot(rows){
        const contexts=keys.map(([journey,leg],i)=>({
            key:[journey,"ffffffff-ffff-ffff-ffff-ffffffffffff",String(leg)],
            counts:Array(5).fill(long),role_ids:Array.from({length:6},(_,j)=>rows[i*6+j]?.row[0]??null),rows:rows.slice(i*6,(i+1)*6).map(x=>x.entry)
        }));
        const dynamic={closed:true,step:long,publicationSequence:long,lastTransition:long,all:contexts,
            saturated:true,lastError:["E".repeat(48),"2147483647"],
            "List.of(Long.toString(contextOmissions),Long.toString(staleCompletions),Long.toString(closedPoints),\n                Long.toString(wrongThread),Long.toString(errors),Long.toString(publicationRefusals))":Array(6).fill(long)};
        const out={};
        for(const [key,expr]of puts){
            if(expr in dynamic){out[key]=dynamic[expr];continue;}
            if(/^Long\.toString\((\w+)\)$/.test(expr)){out[key]=dynamic[expr.match(/^Long\.toString\((\w+)\)$/)[1]];assert(out[key]!==undefined,"dynamic "+key);continue;}
            let literal=expr;
            if(literal.startsWith("List.of("))literal="["+literal.slice(8,-1)+"]";
            for(const [name,value]of Object.entries(constants))literal=literal.replace(new RegExp("\\b"+name+"\\b","g"),String(value));
            try{out[key]=JSON.parse(literal);}catch{throw Error("Unhandled projection expression "+key+" "+expr);}
        }
        return out;
    }
    const refusal=(bound)=>({schema:1,serialization_refused:true,parent_component_bytes_bound:bound.bytes,parent_line_chars_bound:bound.line,
        byte_limit:65536,line_limit:512,step:long,publication:long,transition_ns:long,closed:true,normal_contexts:4,observer_errors:long});
    const cases=[
        ["full_24_role_ascii", "12345.678901234567","light_rail_3r_rht",false],
        ["full_24_role_widest_finite_ascii", "-1.7976931348623157E308","M".repeat(128),false],
        ["full_24_role_escaped", "-1.7976931348623157E308",("<&'\"\\\n\u2028😀").repeat(32),false],
        ["full_24_role_line_escape", "0.0","\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\",false],
        ["surrogate_prefix_and_nonfinite", "nonfinite:-Infinity","x".repeat(127)+"😀yy",true],
        ["single_row_line_refusal", "0.0","\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\",false,1],
        ["single_row_surrogate_and_nonfinite", "nonfinite:-Infinity","x".repeat(127)+"😀yy",true,1]
    ];
    const results=[];
    for(const [name,num,model,nf,rowCount=24]of cases){
        const rows=Array.from({length:rowCount},(_,i)=>makeRow(524265+i,num,model,nf));
        const out=snapshot(rows),json=gson(out,true),m=metric(json),bound={bytes:m.bytes+2*m.lines+64,line:m.max_line_utf16+66};
        const allowed=bound.bytes<=65536&&bound.line<=512;
        const emitted=allowed?out:refusal(bound),text=gson(emitted,true);
        const parent=gson({schema:1,rail_boarding_controller_observation:JSON.parse(text)},true);
        const empty=gson({schema:1},true),delta=bytes(parent)-bytes(empty),pm=metric(parent);
        assert(delta<=65536&&pm.max_line_utf16<=512,"actual parent guard "+name);
        assert(delta<=metric(text).bytes+2*metric(text).lines+64,"parent byte reserve "+name);
        const decoded=allowed?JSON.parse(parent).rail_boarding_controller_observation.contexts.flatMap(c=>c.rows.map(([id,p])=>{
            const parsed=JSON.parse(p.join(""));assert(parsed[0]===id,"row ID match");return parsed;})):null;
        if(allowed)assert(JSON.stringify(decoded)===JSON.stringify(rows.map(x=>x.row)),"whole parent round trip");
        results.push({name,constructed_not_runtime:true,raw:metric(json),bound,allowed,actual_emitted_component:metric(text),
            actual_parent_added_bytes:delta,actual_parent_max_line_utf16:pm.max_line_utf16,
            maximum_fragments:Math.max(...rows.map(x=>x.parts.length)),maximum_fragment_utf16:Math.max(...rows.flatMap(x=>x.parts.map(p=>p.length))),
            rows:rowCount,contexts:4,all_decoded_fields_preserved:allowed?true:null,refusal_explicit:!allowed,
            full_emitted_component:text});
    }
    const posture=(requested,query)=>({schema:1,context:["international_train","ffffffff-ffff-ffff-ffff-ffffffffffff","2"],
        step:long,requested_vehicle:requested,native_query_evaluated:query,native_query_result:query?false:null,
        returned_riding_vehicle:"",server_tick:long,native_millis:long,observed_at_nanos:long,client_copy_nanos:long,
        scope:"Original server argument and returned Reading; requested0 is not queried; timestamps are non-atomic, not packet/admission instruction times"});
    const pm=posture(long,true),pjson=gson(pm,true),pmet=metric(pjson);
    const mk=(add)=>({schema:1,native_journey_observations:Object.fromEntries(keys.map(([journey,leg])=>{
        const sample=()=>({sample:2147483647,server_tick:0,native_millis:0,fleet:[],server_player:{},client_player:[],...(add?{rail_boarding_controller_reading:pm}:{})});
        return [journey+"_leg"+leg+"_boarding",{history:Array.from({length:8},sample),waiting_posture_events:Object.fromEntries(
            ["first_wait_drift","client_wait_crouch_observed","platform_height_lost"].map(k=>[k,sample()]))}];
    }))});
    const before=gson(mk(false),true),after=gson(mk(true),true);
    const post={copies:44,original_contexts:4,history_per_context:8,first_reasons_per_context:3,
        standalone:pmet,conservative_parent_bytes_per_copy:pmet.bytes+12*pmet.lines+64,
        conservative_parent_line_utf16:pmet.max_line_utf16+80,actual_all_copy_added_bytes:bytes(after)-bytes(before),
        actual_parent_max_line_utf16:metric(after).max_line_utf16,max_parent_bytes_per_copy:1536,
        all_copy_byte_bound:44*1536,no_query:posture("0",false),
        full_one_copy:pjson,full_44_copy_parent:after};
    assert(post.conservative_parent_bytes_per_copy<=1536&&post.conservative_parent_line_utf16<=512,"posture reserve");
    assert(post.actual_all_copy_added_bytes<=44*1536&&post.actual_parent_max_line_utf16<=512,"all44 parent copy envelope");
    assert(post.no_query.native_query_evaluated===false&&post.no_query.native_query_result===null,"requested0 unqueried");
    return {schema:"phase6.rail-controller-whole-parent-static-projection.v1",
        source:G.identity(helper),scope:"Pure text/source-derived Gson-compatible JSON model, not JVM or hosted execution. Runtime full serialized size/line refusal is authoritative.",
        numeric:"Integer identifiers and finite doubles are strings before JSON; no Java long is converted through JS Number.",
        source_snapshot_keys:puts.map(x=>x[0]),cases:results,posture:post,
        combined_new_component_and_posture_upper_bytes:65536+44*1536,
        all_cases_exercised:true};
}

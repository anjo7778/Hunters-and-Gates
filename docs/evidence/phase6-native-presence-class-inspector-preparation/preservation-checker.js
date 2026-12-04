(function(i,H,D){
const need=(v,m)=>{if(!v)throw Error(m);};
const {baseline,workflow,script,specText,patch,lock}=i,spec=JSON.parse(specText);
const expected={baseline:"a7184191c62b8efead5b3d7c1afa92c35e7fa36e",workflow:"f54bd0c242005996da5150047ddff116b1eef7fd",script:"b82a894b7876aa4937941cd54e6092a64d29d07e",specText:"14a8e6ba6f4251874680842cd7e094970bef2a2d",patch:"00872612f26ad1aeb5c7407e7740640e720cebcf",lock:"4f44c9054dabc6b0cb4e0d4e983cbb2d00dc7345"};
for(const [key,sha] of Object.entries(expected))need(H.blob(i[key])===sha,"identity "+key);
need(D.apply(baseline,patch)===workflow&&D.apply(workflow,patch,true)===baseline,"whole forward/reverse");
function embedded(w){const b=w.indexOf('          """'),e=w.indexOf("      - name: Preserve full original dependency",b);need(b>=0&&e>b,"embed bounds");return w.slice(b,e).slice(0,-1).split("\n").map(l=>{need(l.startsWith("          "),"indent");return l.slice(10);}).join("\n")+"\n";}
const prior=embedded(baseline);need(embedded(workflow)===script,"embedded Python");
const wl=workflow.split("\n"),sp=wl.indexOf("      CLASS_INSPECTION_SPEC_JSON: >-");need(sp>=0&&JSON.stringify(JSON.parse(wl[sp+1].trim()))===JSON.stringify(spec),"embedded spec");
const rows=JSON.parse(lock).mods.filter(x=>x.filename===spec.jar.filename);need(rows.length===1&&JSON.stringify(rows[0])===JSON.stringify(spec.jar),"exact complete lock row");
const li=H.identity(lock);need(li.git_blob===spec.lock.git_blob&&li.sha256===spec.lock.sha256&&li.size_bytes===spec.lock.bytes,"lock hashes");
function part(s,n){const m=new RegExp("^(?:def|class) "+n+"[(:]","m").exec(s);need(m,"section "+n);const t=s.slice(m.index),e=/\n(?:def |class |if __name__ )/.exec(t);return e?t.slice(0,e.index):t;}
const unchanged=["require","identity","bounded","file_identity","NoRedirect","api","git","download_pinned_jar","portable"];for(const n of unchanged)need(part(prior,n)===part(script,n),"unchanged "+n);
need(part(prior,"inspect_members").replace('"Selected DivineAltars class identity differs"','"Selected fixed class identity differs"').replaceAll('str(target.relative_to(OUT))','target.relative_to(OUT).as_posix()')===part(script,"inspect_members"),"selected extraction bounded delta");
need(part(prior,"main").replaceAll('str(jar_path.relative_to(OUT))','jar_path.relative_to(OUT).as_posix()')===part(script,"main"),"main POSIX path only");
need(workflow.includes("runs-on: windows-latest")&&workflow.includes("timeout-minutes: 15"),"host/job bounds");
need(workflow.indexOf("git config --global core.autocrlf false")<workflow.indexOf("uses: actions/checkout@"),"exact checkout setup order");
need(!script.includes("preexec_fn=")&&!script.includes("resource.setrlimit")&&!script.includes(", resource,"),"no Unix process API");
need(spec.classes.length===1&&spec.classes[0].expected===null&&spec.classes[0].owner==="com.nexshey.huntersociety.presence.HunterPresenceManager","single nullable class identity");
need(JSON.stringify(spec.classes[0].required_methods)===JSON.stringify(["maintainAmbientPresence","assignAmbientGroup","findDryHunterSpawn","isDryHunterSpawn"]),"named actual methods");
const c=spec.limits;need(c.javap_output_bytes===4194304&&c.javap_seconds===90&&c.stdout_chunk_bytes===65536&&c.javap_shutdown_seconds===10&&c.portable_total_bytes===4194304&&c.class_bytes===2097152&&c.receipt_bytes===131072,"caps");
const drain=part(script,"bounded_javap");for(const text of ["stdout=subprocess.PIPE","stdin=subprocess.DEVNULL","daemon=True","kept = chunk[:remaining]","if len(chunk) > remaining:","process.kill()", 'reader.join(timeout=SPEC["limits"]["javap_shutdown_seconds"])',"require(process.poll() is not None and not reader.is_alive()"])need(drain.includes(text),"drain bound "+text);
function model(chunks,o={}){let bytes=0,overflow=false;for(const n of chunks){need(Number.isInteger(n)&&n>=0&&n<=65536,"model read bound");const remaining=c.javap_output_bytes-bytes;bytes+=Math.min(n,remaining);if(n>remaining){overflow=true;break;}}const stopped=o.stopped!==false;return{bytes,overflow,portable_derived_allowed:stopped,complete:stopped&&!o.timeout&&(o.code??0)===0&&o.eof!==false&&!overflow&&!o.error&&bytes<c.javap_output_bytes};}
const full=Array(64).fill(65536),controls=[
["short complete",model([1234]),true],
["exact cap incomplete",model(full),false],
["overflow one byte",model([...full,1]),false],
["timeout",model([100],{timeout:true}),false],
["reader error",model([100],{error:"OSError"}),false],
["missing EOF",model([100],{eof:false}),false],
["nonzero exit",model([100],{code:1}),false],
["writer still active",model([100],{stopped:false}),false]];
for(const [name,r,want] of controls)need(r.complete===want&&r.bytes<=c.javap_output_bytes,"model "+name);
need(controls[2][1].overflow&&!controls[7][1].portable_derived_allowed,"overflow/inflight facts");
return{schema:1,kind:"presence_static_inspector_preservation_and_cap_model",identities:Object.fromEntries(Object.entries(i).map(([k,v])=>[k,H.identity(v)])),workflow_hunks:(patch.match(/^@@ /gm)||[]).length,whole_forward_reverse_exact:true,embedded_python_and_spec_exact:true,unchanged_functions:unchanged,selected_extraction_delta:"Generic error text and portable POSIX path only.",main_delta:"Original-JAR portable POSIX path only.",lock_full_row_exact:true,cap_models:controls.map(([name,result,expected])=>({name,result,expected_complete:expected})),limits:"Pure V8 text/equality and cap-arithmetic controls only. No Python syntax execution, Windows subprocess/thread, javap, JAR download, native gameplay or original failure attribution."};
})
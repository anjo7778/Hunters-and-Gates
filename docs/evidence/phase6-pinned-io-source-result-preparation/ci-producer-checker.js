(function reviewIoResultKey(input,G){
  const need=(v,n)=>{if(!v)throw new Error(n);};
  const expected={"producer":"6d3e201b6c59dd141047a47525228288115194ec","workflow":"05bd75a4caecca844960f3425ce82340753d9953","spec":"1afce68ab6bba9e4eaf4c75d4052ea4ffb97c83f","base-producer":"bf1d7974910defa319d4d0390c1ddf09f350cb4c","base-workflow":"9acbd5442101df056cc3629d444b02cb95113d6e","base-spec":"2d00c3a137352187378ee7e079d1c091010aded1","derivation":"f3068cda98a5af183e6a0429ae1043119f18f012","patch":"0488fa843a469aa6920dd06ef416ef4b72c260b9","actual-process-log":"878fd233eed5fe53cca383ae2f0288a1d921d7f0"};
  const identities={};for(const [k,sha]of Object.entries(expected)){identities[k]=G.identity(input[k]);need(identities[k].git_blob===sha,"identity "+k);}
  const deriv=JSON.parse(input.derivation),paths={"preparation/producer.py":"producer","preparation/workflow.yml":"workflow","preparation/spec.json":"spec"},indexed=[];
  for(const file of deriv.files){const key=paths[file.path];need(!!key,"path");const base=input["base-"+key],current=input[key];let f=base,r=current;
    for(const e of file.edits.slice().sort((a,b)=>b.before_offset_utf16-a.before_offset_utf16)){need(f.slice(e.before_offset_utf16,e.before_offset_utf16+e.old.length)===e.old,"indexed before");f=f.slice(0,e.before_offset_utf16)+e.new+f.slice(e.before_offset_utf16+e.old.length);}
    for(const e of file.edits.slice().sort((a,b)=>b.after_offset_utf16-a.after_offset_utf16)){need(r.slice(e.after_offset_utf16,e.after_offset_utf16+e.new.length)===e.new,"indexed after");r=r.slice(0,e.after_offset_utf16)+e.old+r.slice(e.after_offset_utf16+e.new.length);}
    need(f===current&&r===base,"indexed complete "+key);indexed.push({key,edits:file.edits.length,forward_reverse:true});
  }
  function defs(s){const rows=[...s.matchAll(/^(?:def [A-Za-z_]+\(|class NoRedirect\()/gm)].map(m=>({start:m.index,name:/^(?:def |class )([A-Za-z_]+)/.exec(m[0])[1]}));const out={};for(const row of rows){let end=s.length;const tail=s.slice(row.start+1);const next=/^\S[^\n]*/m.exec(tail);if(next)end=row.start+1+next.index;out[row.name]=s.slice(row.start,end);}return out;}
  const bd=defs(input["base-producer"]),cd=defs(input.producer),unchanged=[];for(const [name,text]of Object.entries(bd)){if(name==="portable")continue;need(cd[name]===text,"whole definition "+name);unchanged.push({name,identity:G.identity(text)});}
  need(unchanged.length===13,"12 defs plus NoRedirect");
  const wfLines=input.workflow.split("\n"),run=wfLines.indexOf("        run: |");need(run>=0,"literal script");let end=run+1;while(end<wfLines.length&&wfLines[end].startsWith("          "))end++;
  const embedded=wfLines.slice(run+1,end).map(s=>s.slice(10)).join("\n")+"\n";
  need(embedded===input.producer,"exact complete embedded Python");
  const spec=JSON.parse(input.spec),baseSpec=JSON.parse(input["base-spec"]),key=wfLines.indexOf("      IO_SOURCE_INSPECTION_SPEC_JSON: >-");
  need(key>=0&&JSON.stringify(JSON.parse(wfLines[key+1].trim()))===JSON.stringify(spec),"exact embedded spec");
  need(spec.ready===false,"not ready");
  const diff=[];function compare(a,b,path){if(JSON.stringify(a)===JSON.stringify(b))return;if(a&&b&&typeof a==="object"&&typeof b==="object"&&Array.isArray(a)===Array.isArray(b)){const keys=new Set([...Object.keys(a),...Object.keys(b)]);for(const k of keys)compare(a[k],b[k],path+"/"+k);}else diff.push({path,before:a,after:b});}compare(baseSpec,spec,"");
  const allowed=["/helper_branch","/materialization/project_files/1/text","/materialization/project_files/1/size_bytes","/materialization/project_files/1/sha256","/materialization/project_files/1/git_blob"];
  need(diff.length===allowed.length&&diff.every(d=>allowed.includes(d.path)),"only intended spec changes");
  const old=baseSpec.materialization.project_files[1],now=spec.materialization.project_files[1];
  need(now.text===old.text.replace("additionalMinecraftArtifacts.put('sourcesWithNeoForge',","additionalMinecraftArtifacts.put('gameSourcesWithNeoForge',"),"one actual result key");
  const id=G.identity(now.text);need(id.size_bytes===now.size_bytes&&id.sha256===now.sha256&&id.git_blob===now.git_blob,"mini project exact identity");
  need(input["actual-process-log"].includes("Unknown result: sourcesWithNeoForge. Available results: [")&&input["actual-process-log"].includes(", gameSourcesWithNeoForge,")&&input["actual-process-log"].includes("> Task :createMinecraftArtifacts FAILED"),"actual saved log supports key correction");
  need(spec.archive.bytes===9400903&&spec.archive.sha256==="cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3","historical archive exact");
  need(spec.members.length===20&&spec.members.filter(x=>x.expected!==null).length===10&&spec.source_pins.length===8,"all selectors and pins");
  need(JSON.stringify(spec.limits)===JSON.stringify(baseSpec.limits),"all caps unchanged");
  need(JSON.stringify(spec.materialization.command)===JSON.stringify(baseSpec.materialization.command)&&spec.materialization.result===baseSpec.materialization.result,"command/result path unchanged");
  need(input.producer.includes('materialization.get("process_stopped") is True and materialization.get("reader_stopped") is True')&&input.producer.includes('entry["state"] = "omitted_aggregate_portable_bound"')&&input.producer.includes('candidates.insert(0, (receipt, OUT / "inspection.json"))'),"bounded log export guards");
  return {schema:1,kind:"independent_io_result_key_and_whole_retained_log_static_proof",identities,indexed_forward_reverse:indexed,complete_unchanged_definitions:unchanged,embedded_python_exact:true,embedded_spec_equal:true,spec_only_changes:diff,new_project_file:id,actual_log_basis:true,fixed_archive_unchanged:true,fixed20members_and10known_pins_unchanged:true,limits_unchanged:true,scope:"Exact V8 source/data comparisons only; no Python/Gradle/native execution or accepted-log parser simulation."};
})
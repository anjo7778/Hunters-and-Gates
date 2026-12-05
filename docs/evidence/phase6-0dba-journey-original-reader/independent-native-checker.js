(function checkCurrentJourneyReader(input,H){
"use strict";
const need=(ok,label)=>{if(!ok)throw new Error(label);};
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const pins={producer:"88a8c25ad9d9fed4e6e6c9d5a6f6c414bb964620",workflow:"dd35fee42ea352944fee39ba7b96d4cfcbe36238",decoder:"d330fa129fba75889f57f582c6b840a2f5ba1ef2"};
const basePins={producer:"c79061effdd3ae34aa8d8bfec74bc8789cda593a",workflow:"10226585d1bf7352f9ef70ea114eb194656717cf",decoder:"b57d52013ec1b093131186fb05b4357ebe69bc29"};
const results=[];
for(const row of input.derivation.rows){
 const a=input.baseline[row.kind],b=input.candidate[row.kind];
 need(typeof a==="string"&&typeof b==="string","source "+row.kind);
 need(H.blob(a)===basePins[row.kind]&&H.blob(b)===pins[row.kind],"pinned "+row.kind);
 need(same(H.identity(a),row.baseline)&&same(H.identity(b),row.candidate),"identities "+row.kind);
 let forward=a;for(const e of row.edits){need(Number.isSafeInteger(e.index)&&e.index>=0&&forward.slice(e.index,e.index+e.before.length)===e.before,"forward "+row.kind+" "+e.label);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);}
 need(forward===b,"whole forward "+row.kind);
 let reverse=b;for(const e of row.edits.slice().reverse()){need(reverse.slice(e.index,e.index+e.after.length)===e.after,"reverse "+row.kind+" "+e.label);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
 need(reverse===a,"whole reverse "+row.kind);
 results.push({kind:row.kind,baseline:H.identity(a),candidate:H.identity(b),edits:row.edits.length,complete_forward_exact:true,complete_reverse_exact:true});
}
function pyFunction(source,name){const lines=source.split("\n"),start=lines.findIndex(s=>s.startsWith("def "+name+"("));need(start>=0,"Python "+name);let end=start+1;while(end<lines.length&&(lines[end]===""||/^\s/.test(lines[end])))end++;return lines.slice(start,end).join("\n").trimEnd()+"\n";}
const pyNames=["require","unique","invalid_constant","decode","identity","write_json","read_bounded","api","git","source_proof","download_original","inspect_zip","check_originals","report_sections","collector_excerpts","export_frames"];
const python=pyNames.map(name=>{const a=pyFunction(input.baseline.producer,name),b=pyFunction(input.candidate.producer,name);need(a===b,"complete Python "+name);return {name,identity:H.identity(b)};});
function jsFunction(source,name){const start=source.indexOf("  function "+name+"(");need(start>=0,"JavaScript "+name);const tail=source.slice(start+1),next=/\n  (?:function |return Object\.freeze)/.exec(tail);need(next,"JavaScript boundary "+name);return source.slice(start,start+1+next.index).trimEnd()+"\n";}
const jsNames=["fail","need","object","keys","int","same","validUnicode","utf8Length","encodeUtf8Strict","bytes","identityBytes","checkIdentity","decodeBase64Strict","decodeUtf8Strict","strictJson","frameBytes","verifyGzipOriginal"];
const javascript=jsNames.map(name=>{const a=jsFunction(input.baseline.decoder,name),b=jsFunction(input.candidate.decoder,name);need(a===b,"complete JavaScript "+name);return{name,identity:H.identity(b)};});
function hashPrefix(s){const a=s.indexOf("function utf8(s)"),b=s.indexOf("\nfunction ",s.indexOf("function identity(s)"));need(a>=0&&b>a,"hash prefix");return s.slice(a,b);}
need(hashPrefix(input.baseline.decoder)===hashPrefix(input.candidate.decoder),"all hash primitive bytes");
const w=input.candidate.workflow,p=input.candidate.producer,d=input.candidate.decoder;
const marker='          """Inspect one fixed original modern-journey artifact; never native qualification."""';
const start=w.indexOf(marker),end=w.indexOf("\n      - ",start);need(start>=0&&end>start,"embedded producer boundary");
const embedded=w.slice(start,end+1).split("\n").map((line,i,a)=>line.startsWith("          ")?line.slice(10):line).join("\n");
need(embedded===p,"entire embedded Python");
const wm=/^        (\{"schema":1,.*\})$/m.exec(w),dm=/^  const FIXED_SPEC=(\{.*\});$/m.exec(d);
need(wm&&dm&&same(JSON.parse(wm[1]),input.spec)&&same(JSON.parse(dm[1]),input.spec),"spec embedding");
need(input.spec.ready===false&&input.spec.source_commit==="d285f20293a1d60d08a8604749ab5467f4c59d6c"&&input.spec.event_head==="0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"&&input.spec.artifact_id===15899196582,"fixed current source");
need(p.includes('MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512')&&p.includes('PORTABLE_TOTAL = 4 << 20'),"unchanged custody caps");
need(d.includes('original-result.json.gz')&&d.includes('decodeGzipBounded(frameBytes(frame),frame.header.original)')&&d.includes('strict_parse_unavailable'),"lossless report interface");
return {schema:1,kind:"independent_current_journey_reader_source_proof",reconstruction:results,shared_complete_python:python,shared_complete_javascript:javascript,hash_primitive_prefix_exact:true,whole_embedded_producer_exact:true,fixed_spec_exact:true,ready:false,execution_scope:"Source-only V8 reconstruction and identity checks. No reader, decoder, gzip, original or synthetic log, Python, native task or hosted workflow was executed."};
})
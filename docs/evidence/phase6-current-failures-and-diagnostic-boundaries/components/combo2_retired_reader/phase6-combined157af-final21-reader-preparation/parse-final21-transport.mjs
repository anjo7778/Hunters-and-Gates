/* Standalone pure-V8 final21 reader transport parser. No I/O, network, filesystem or native execution.
 * Hash/UTF8/base64/strict-JSON primitives derive from reviewed7852e040beff662ebf95dbcabb83d4003375c934.
 * Writer 88f78fb911834bae4c2d89296c137b60fa1982fe; export_frames parent1352beef unchanged.
 * parseHostedLog(log,{helper_commit:actual40Hex,spec:actualFilledSpec}) refuses unfilled identities.
 * Gzip decoding is separate; PNG data URLs contain the exact authenticated payload bytes.
 */
(function(){
"use strict";
function utf8(s){const a=[];for(const ch of s){let c=ch.codePointAt(0);if(c>=0xD800&&c<=0xDFFF)c=0xFFFD;if(c<128)a.push(c);else if(c<2048)a.push(192|(c>>6),128|(c&63));else if(c<65536)a.push(224|(c>>12),128|((c>>6)&63),128|(c&63));else a.push(240|(c>>18),128|((c>>12)&63),128|((c>>6)&63),128|(c&63));}return a;}
function padded(a){const b=Array.from(a),n=b.length;b.push(128);while(b.length%64!==56)b.push(0);const hi=Math.floor(n/536870912),lo=(n*8)>>>0;for(let s=24;s>=0;s-=8)b.push((hi>>>s)&255);for(let s=24;s>=0;s-=8)b.push((lo>>>s)&255);return b;}
function hex(h){return h.map(x=>(x>>>0).toString(16).padStart(8,"0")).join("");}
function sha1(a){const b=padded(a),h=[0x67452301,0xefcdab89,0x98badcfe,0x10325476,0xc3d2e1f0];const rol=(x,n)=>(x<<n)|(x>>>(32-n));for(let p=0;p<b.length;p+=64){const w=[];for(let i=0;i<16;i++)w[i]=(b[p+i*4]<<24)|(b[p+i*4+1]<<16)|(b[p+i*4+2]<<8)|b[p+i*4+3];for(let i=16;i<80;i++)w[i]=rol(w[i-3]^w[i-8]^w[i-14]^w[i-16],1);let[a0,b0,c,d,e]=h;for(let i=0;i<80;i++){let f,k;if(i<20){f=(b0&c)|(~b0&d);k=0x5a827999;}else if(i<40){f=b0^c^d;k=0x6ed9eba1;}else if(i<60){f=(b0&c)|(b0&d)|(c&d);k=0x8f1bbcdc;}else{f=b0^c^d;k=0xca62c1d6;}const t=(rol(a0,5)+f+e+k+w[i])|0;e=d;d=c;c=rol(b0,30);b0=a0;a0=t;}[a0,b0,c,d,e].forEach((v,i)=>h[i]=(h[i]+v)|0);}return hex(h);}
function sha256(a){const b=padded(a),h=[0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19],k=[0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2],rr=(x,n)=>(x>>>n)|(x<<(32-n));for(let p=0;p<b.length;p+=64){const w=[];for(let i=0;i<16;i++)w[i]=(b[p+i*4]<<24)|(b[p+i*4+1]<<16)|(b[p+i*4+2]<<8)|b[p+i*4+3];for(let i=16;i<64;i++){const x=w[i-15],y=w[i-2];w[i]=((rr(x,7)^rr(x,18)^(x>>>3))+w[i-16]+(rr(y,17)^rr(y,19)^(y>>>10))+w[i-7])|0;}let[a0,b0,c,d,e,f,g,hh]=h;for(let i=0;i<64;i++){const t1=(hh+(rr(e,6)^rr(e,11)^rr(e,25))+((e&f)^(~e&g))+k[i]+w[i])|0,t2=((rr(a0,2)^rr(a0,13)^rr(a0,22))+((a0&b0)^(a0&c)^(b0&c)))|0;hh=g;g=f;f=e;e=(d+t1)|0;d=c;c=b0;b0=a0;a0=(t1+t2)|0;}[a0,b0,c,d,e,f,g,hh].forEach((v,i)=>h[i]=(h[i]+v)|0);}return hex(h);}
function identity(s){const b=utf8(s);return {size_bytes:b.length,sha256:sha256(b),git_blob:sha1([...utf8("blob "+b.length+"\0"),...b])};}

  const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,metadataBytes:1024*1024,pngBytes:2*1024*1024,frames:512,inventoryItems:4120,originalBytes:32*1024*1024,jsonDepth:64,jsonNodes:100000});
  const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
  const WRITER_SCRIPT="88f78fb911834bae4c2d89296c137b60fa1982fe";
  const LANES={"core":{"job":"build-and-test","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-test-results-{source}","huntersgates-{source}"],"png_candidates":[]},"staff":{"job":"native-staff / native-staff-candidate","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["wukong-native-staff-diagnostics"],"png_candidates":["client-evidence/staff_idle.png","client-evidence/staff_dodge.png","client-evidence/staff_heavy_scaled.png"]},"client":{"job":"client-smoke / rendered-client","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-rendered-client-{source}"],"png_candidates":["phone_identity.png","sanctuary_vault_rejoined.png"]},"city":{"job":"city-smoke / rendered-cities","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-rendered-cities-{source}"],"png_candidates":["cities_creation.png","city_rejoined.png"]},"journey":{"job":"modern-smoke / rendered-journeys","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-modern-journeys-{source}"],"png_candidates":["passenger_flight_leg1_arrival.png","private_charter_leg1_arrival.png","reopened_property.png"]},"ferry":{"job":"modern-smoke / rendered-coastal-ferry","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-modern-coastal-ferry-{source}"],"png_candidates":["coastal_ferry_leg1_arrival.png","return_ferry_leg1_arrival.png"]},"city-order-3":{"job":"city-smoke / independent-city-orders (3)","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-city-order-3-{source}"],"png_candidates":["forward_creation.png","reverse_creation.png"]},"city-order-23":{"job":"city-smoke / independent-city-orders (23)","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-city-order-23-{source}"],"png_candidates":["forward_creation.png","reverse_creation.png"]},"modern-order-24":{"job":"modern-smoke / independent-modern-orders (24)","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-modern-order-24-{source}"],"png_candidates":["modern-order-24-forward/modern-evidence/creation.png","modern-order-24-reverse/modern-evidence/creation.png"]},"modern-order-29":{"job":"modern-smoke / independent-modern-orders (29)","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-modern-order-29-{source}"],"png_candidates":["modern-order-29-forward/modern-evidence/creation.png","modern-order-29-reverse/modern-evidence/creation.png"]},"city-disabled":{"job":"city-smoke / city-disabled-order-control","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-city-disabled-order-control-{source}"],"png_candidates":[]},"native-modern":{"job":"modern-smoke / native-modern","workflow":".github/workflows/powers.yml","role":"merge","artifact_names":["huntersgates-modern-native-{source}"],"png_candidates":[]},"preflight-linux":{"job":"exact-workshop-preflight","workflow":".github/workflows/phase6-workshop-preflight.yml","role":"head","artifact_names":["phase6-workshop-diagnostic-{source}"],"png_candidates":[]},"preflight-windows":{"job":"windows-workshop-qualification","workflow":".github/workflows/phase6-workshop-preflight.yml","role":"head","artifact_names":["phase6-workshop-windows-{source}"],"png_candidates":[]},"restart-linux":{"job":"native-process-restart (ubuntu-latest, Linux)","workflow":".github/workflows/phase6-workshop-restart.yml","role":"head","artifact_names":["phase6-workshop-restart-Linux-{source}"],"png_candidates":[]},"restart-windows":{"job":"native-process-restart (windows-latest, Windows)","workflow":".github/workflows/phase6-workshop-restart.yml","role":"head","artifact_names":["phase6-workshop-restart-Windows-{source}"],"png_candidates":[]},"compatibility":{"job":"compatibility","workflow":".github/workflows/compatibility.yml","role":"merge","artifact_names":["neoforge-1.21.1-results-{run}"],"png_candidates":[]},"currency":{"job":"currency-trial","workflow":".github/workflows/currency-candidate.yml","role":"merge","artifact_names":[],"png_candidates":[]},"history":{"job":"history-rules","workflow":".github/workflows/history-rules.yml","role":"merge","artifact_names":[],"png_candidates":[]},"delivery":{"job":"upgrade","workflow":".github/workflows/delivery-smoke.yml","role":"head_and_base","artifact_names":[],"png_candidates":[]},"curios":{"job":"audit","workflow":".github/workflows/curios-dependency-audit.yml","role":"no_checkout","artifact_names":[],"png_candidates":[]}};
  const WRITER_LIMITS={"portable_payload_bytes":4194304,"portable_png_total_bytes":2097152,"portable_png_member_bytes":4000000,"original_logs_max_bytes":16777216,"selected_text_member_bytes":33554432,"replay_seconds_per_lane":300};
  const SUMMARY_SCOPE=["Every original failure/skip/missing input remains explicit; inspection completion never qualifies native behavior.","Each complete original ZIP is retained in the90-day custody artifact even if later inspection fails. Successful archive inspections record all-member CRC/hash and post-replay byte checks; any incomplete custody remains explicit.","Read-only replay uses exact original Python verifier APIs/CLIs only. No collector, JVM, Gradle, Minecraft, display, publishing or ref action.","Per-artifact bounds are separately reviewed custody limits; restart raw files are streamed whole, not truncated to JSON limits.","PNG samples are exact optional manual-review candidates; no visual acceptance is manufactured, and failed verifiers may not reach image checks.","Full original Actions logs are never requested here; fixed already-preserved Git log bytes are separately authenticated and retained.","Core candidate package is not a public release. Source21, release12+publisher, activation and released-pack operation checks remain distinct."];
  const INDEX_SCOPE="Framing records emission only; root must verify complete recovered bytes. Full inventory and original ZIPs remain in the custody artifact. Base64 adds one-third payload size plus bounded line breaks.";
  function fail(code){throw new Error("FINAL21_READER_"+code);}
  function need(value,code){if(!value)fail(code);}
  function object(x){return x!==null&&typeof x==="object"&&!Array.isArray(x);}
  function keys(x,names,code){need(object(x),code+"_OBJECT");const a=Object.keys(x).sort(),b=names.slice().sort();need(a.length===b.length&&a.every((s,i)=>s===b[i]),code+"_KEYS");}
  function int(x,min,max,code){need(Number.isSafeInteger(x)&&x>=min&&x<=max,code);}
  function same(a,b){
    if(a===b)return true;
    if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));
    if(!object(a)||!object(b))return false;
    const x=Object.keys(a).sort(),y=Object.keys(b).sort();
    return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));
  }
  function validUnicode(s){
    for(let i=0;i<s.length;i++){const a=s.charCodeAt(i);if(a>=0xd800&&a<=0xdbff){need(i+1<s.length,"LONE_SURROGATE");const b=s.charCodeAt(++i);need(b>=0xdc00&&b<=0xdfff,"LONE_SURROGATE");}else need(a<0xdc00||a>0xdfff,"LONE_SURROGATE");}
    return s;
  }
  function utf8Length(s){validUnicode(s);let n=0;for(const ch of s){const c=ch.codePointAt(0);n+=c<128?1:c<2048?2:c<65536?3:4;}return n;}
  function encodeUtf8Strict(s){need(typeof s==="string","TEXT_TYPE");validUnicode(s);return Uint8Array.from(utf8(s));}
  function bytes(x){need(x instanceof Uint8Array,"BYTE_ARRAY_REQUIRED");return x;}
  function identityBytes(input){
    const a=bytes(input),head=utf8("blob "+a.length+"\0"),all=new Uint8Array(head.length+a.length);all.set(head);all.set(a,head.length);
    return {bytes:a.length,sha256:sha256(a),git_blob:sha1(all)};
  }
  function checkIdentity(x,max,code){keys(x,["bytes","sha256","git_blob"],code);int(x.bytes,0,max,code+"_BYTES");need(typeof x.sha256==="string"&&SHA256.test(x.sha256)&&typeof x.git_blob==="string"&&SHA1.test(x.git_blob),code+"_DIGEST");}
  function decodeBase64Strict(s,expectedBytes,maxBytes){
    need(typeof s==="string","BASE64_TYPE");int(expectedBytes,0,maxBytes,"BASE64_EXPECTED_BYTES");
    need(s.length===4*Math.ceil(expectedBytes/3)&&s.length%4===0,"BASE64_LENGTH");
    if(s.length===0){need(expectedBytes===0,"EMPTY_BASE64");return new Uint8Array(0);}
    need(/^[A-Za-z0-9+/]*={0,2}$/.test(s),"BASE64_ALPHABET");
    const alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/",lookup=new Int16Array(128);lookup.fill(-1);for(let i=0;i<64;i++)lookup[alphabet.charCodeAt(i)]=i;
    const padding=s.endsWith("==")?2:s.endsWith("=")?1:0;
    need(s.length/4*3-padding===expectedBytes,"BASE64_PADDING_LENGTH");
    if(padding===2)need((lookup[s.charCodeAt(s.length-3)]&15)===0,"BASE64_NONCANONICAL_PAD_BITS");
    if(padding===1)need((lookup[s.charCodeAt(s.length-2)]&3)===0,"BASE64_NONCANONICAL_PAD_BITS");
    const out=new Uint8Array(expectedBytes);let at=0;
    for(let i=0;i<s.length;i+=4){
      const a=lookup[s.charCodeAt(i)],b=lookup[s.charCodeAt(i+1)],c=s[i+2]==="="?0:lookup[s.charCodeAt(i+2)],d=s[i+3]==="="?0:lookup[s.charCodeAt(i+3)];
      need(a>=0&&b>=0&&c>=0&&d>=0,"BASE64_DIGIT");
      if(at<out.length)out[at++]=(a<<2)|(b>>4);
      if(at<out.length)out[at++]=((b&15)<<4)|(c>>2);
      if(at<out.length)out[at++]=((c&3)<<6)|d;
    }
    return out;
  }
  function decodeUtf8Strict(input,maxBytes){
    const a=bytes(input);need(a.length<=maxBytes,"UTF8_BOUND");let text="",parts=[];
    for(let i=0;i<a.length;){
      const b=a[i++];let c,rest,min;
      if(b<128){c=b;rest=0;min=0;}
      else if(b>=0xc2&&b<=0xdf){c=b&31;rest=1;min=0x80;}
      else if(b>=0xe0&&b<=0xef){c=b&15;rest=2;min=0x800;}
      else if(b>=0xf0&&b<=0xf4){c=b&7;rest=3;min=0x10000;}
      else fail("INVALID_UTF8_LEAD");
      need(i+rest<=a.length,"TRUNCATED_UTF8");
      for(let j=0;j<rest;j++){const v=a[i++];need((v&0xc0)===0x80,"INVALID_UTF8_CONTINUATION");c=(c<<6)|(v&63);}
      need(c>=min&&c<=0x10ffff&&(c<0xd800||c>0xdfff),"NONCANONICAL_UTF8");
      text+=String.fromCodePoint(c);if(text.length>=8192){parts.push(text);text="";}
    }
    parts.push(text);return parts.join("");
  }
  function strictJson(text,maxChars){
    need(typeof text==="string"&&text.length<=maxChars,"JSON_BOUND");validUnicode(text);
    let at=0,nodes=0;
    function ws(){while(at<text.length&&/[ \t\r\n]/.test(text[at]))at++;}
    function str(){
      const start=at++;let escaped=false;
      for(;at<text.length;at++){
        const c=text.charCodeAt(at);need(c>=32,"JSON_CONTROL_CHARACTER");
        if(!escaped&&text[at]==='"'){at++;let value;try{value=JSON.parse(text.slice(start,at));}catch(_){fail("JSON_STRING");}return validUnicode(value);}
        if(!escaped&&text[at]==="\\")escaped=true;else escaped=false;
      }fail("JSON_UNTERMINATED_STRING");
    }
    function value(depth){
      need(depth<=LIMITS.jsonDepth&&++nodes<=LIMITS.jsonNodes,"JSON_STRUCTURE_BOUND");ws();const c=text[at];
      if(c==='"')return str();
      if(c==="{"){
        at++;ws();const out=Object.create(null);
        if(text[at]==="}"){at++;return out;}
        for(;;){
          need(text[at]==='"',"JSON_OBJECT_KEY");const key=str();need(!Object.prototype.hasOwnProperty.call(out,key),"JSON_DUPLICATE_KEY");ws();need(text[at++]===":","JSON_COLON");out[key]=value(depth+1);ws();
          if(text[at]==="}"){at++;return out;}need(text[at++]===",","JSON_OBJECT_SEPARATOR");ws();
        }
      }
      if(c==="["){
        at++;ws();const out=[];if(text[at]==="]"){at++;return out;}
        for(;;){out.push(value(depth+1));ws();if(text[at]==="]"){at++;return out;}need(text[at++]===",","JSON_ARRAY_SEPARATOR");}
      }
      for(const [word,result]of [["true",true],["false",false],["null",null]])if(text.startsWith(word,at)){at+=word.length;return result;}
      const match=/^-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?/.exec(text.slice(at));need(match,"JSON_VALUE");
      at+=match[0].length;const number=Number(match[0]);need(Number.isFinite(number),"JSON_NONFINITE");
      if(!/[.eE]/.test(match[0]))need(Number.isSafeInteger(number),"JSON_UNSAFE_INTEGER");
      return number;
    }
    const result=value(0);ws();need(at===text.length,"JSON_TRAILING_DATA");return result;
  }

  function safeName(name){
    need(typeof name==="string"&&name.length>0&&name.length<=2048&&!/[\\:\x00-\x1f\x7f]/.test(name),"UNSAFE_NAME");
    need(!name.startsWith("/")&&!name.endsWith("/")&&name.split("/").every(x=>x&&x!=="."&&x!==".."),"UNSAFE_NAME");
    validUnicode(name);return name;
  }
  function asciiJson(value,pretty,sorted){
    function order(v){
      if(Array.isArray(v))return v.map(order);
      if(object(v)){const out={};for(const key of (sorted?Object.keys(v).sort():Object.keys(v)))out[key]=order(v[key]);return out;}
      return v;
    }
    let text=JSON.stringify(order(value),null,pretty?2:undefined);
    need(typeof text==="string","JSON_SERIALIZE");
    text=text.replace(/[\u007f-\uffff]/g,c=>"\\u"+c.charCodeAt(0).toString(16).padStart(4,"0"));
    if(!pretty){let out="",quoted=false,escaped=false;for(const c of text){out+=c;if(quoted){if(!escaped&&c==='"')quoted=false;if(!escaped&&c==="\\")escaped=true;else escaped=false;}else if(c==='"')quoted=true;else if(c===":"||c===",")out+=" ";}text=out;}
    return text;
  }
  function orderedIdentity(x){return {bytes:x.bytes,sha256:x.sha256,git_blob:x.git_blob};}
  function sourceRole(key,spec){
    const role=LANES[key].role;
    return {role,executed_source:role==="no_checkout"?null:spec.source[role==="head"||role==="head_and_base"?"head":"merge"].commit,
      base_source:role==="head_and_base"?spec.source.base.commit:null};
  }
  function validateExpected(value){
    keys(value,["helper_commit","spec"],"EXPECTED");
    need(typeof value.helper_commit==="string"&&SHA1.test(value.helper_commit),"HELPER_COMMIT");
    let encoded;try{encoded=JSON.stringify(value.spec);}catch(_){fail("EXPECTED_SPEC_JSON");}
    const spec=strictJson(encoded,1024*1024);
    need(spec.schema===1&&spec.ready===true&&spec.repository==="anjo7778/Hunters-and-Gates"&&spec.pull_request===206,"UNFILLED_OR_WRONG_SPEC");
    need(spec.head_branch==="integration/phase6-native-closeout-20261204"&&spec.base_branch==="main"&&spec.helper_branch==="diagnostic/phase6-combined157af-final21-originals-20261205","SPEC_BRANCH");
    need(spec.require_merge_tree_equals_head===true&&typeof spec.case_inventory_review_blob==="string"&&SHA1.test(spec.case_inventory_review_blob),"SPEC_REVIEW");
    keys(spec.source,["head","merge","base"],"SOURCE_ROLES");
    for(const role of ["head","merge","base"]){keys(spec.source[role],["commit","tree"],"SOURCE");need(SHA1.test(spec.source[role].commit)&&SHA1.test(spec.source[role].tree),"SOURCE_ID");}
    need(spec.source.head.tree===spec.source.merge.tree,"MERGE_TREE");
    need(Array.isArray(spec.lanes)&&spec.lanes.length===21&&same(spec.limits,WRITER_LIMITS),"LANE_COUNT_OR_LIMITS");
    const byLane=new Map(),jobs=new Set(),artifacts=new Set();
    for(const lane of spec.lanes){
      need(object(lane)&&Object.prototype.hasOwnProperty.call(LANES,lane.key)&&!byLane.has(lane.key),"UNKNOWN_OR_DUPLICATE_LANE");
      for(const key of ["run_id","run_attempt","job_id"])int(lane[key],1,Number.MAX_SAFE_INTEGER,"LANE_ID");
      need(!jobs.has(lane.job_id),"DUPLICATE_JOB");jobs.add(lane.job_id);
      need(["success","failure","cancelled","timed_out","skipped","neutral","action_required","stale"].includes(lane.job_conclusion),"LANE_CONCLUSION");
      const definition=LANES[lane.key],execution=sourceRole(lane.key,spec);
      need(Array.isArray(lane.artifacts)&&lane.artifacts.length===definition.artifact_names.length,"ARTIFACT_SLOTS");
      for(let i=0;i<lane.artifacts.length;i++){
        const a=lane.artifacts[i],name=definition.artifact_names[i].replace("{source}",execution.executed_source).replace("{run}",String(lane.run_id));
        need(object(a)&&a.role===(i===0?"evidence":"candidate-package")&&a.name===name&&["present","absent"].includes(a.state),"ARTIFACT_SPEC");
        if(a.state==="present"){
          int(a.id,1,Number.MAX_SAFE_INTEGER,"ARTIFACT_ID");need(!artifacts.has(a.id),"DUPLICATE_ARTIFACT");artifacts.add(a.id);
          int(a.bytes,1,512*1024*1024,"ARTIFACT_BYTES");need(typeof a.sha256==="string"&&SHA256.test(a.sha256),"ARTIFACT_DIGEST");
        }else need(lane.job_conclusion!=="success","SUCCESS_ARTIFACT_ABSENT");
      }
      const log=lane.original_log;need(object(log)&&["present","not_requested","retrieval_failed"].includes(log.state),"LOG_CUSTODY");
      if(log.state==="present"){checkIdentity({bytes:log.bytes,sha256:log.sha256,git_blob:log.git_blob},16*1024*1024,"ORIGINAL_LOG");need(SHA1.test(log.retrieval_receipt_blob),"LOG_RETRIEVAL_RECEIPT");}
      if(log.state==="retrieval_failed")need(SHA1.test(log.retrieval_receipt_blob),"FAILED_LOG_RECEIPT");
      need(same(lane.portable_png_members,definition.png_candidates),"PNG_SELECTION");byLane.set(lane.key,lane);
    }
    need(Object.keys(LANES).every(k=>byLane.has(k)),"MISSING_LANE");
    return {helper_commit:value.helper_commit,spec,byLane};
  }
  function classify(name,expected){
    safeName(name);
    if(name==="inspection-summary.json")return {lane:"all21",artifact:null,format:"raw",originalMax:LIMITS.payloadTotal,kind:"inspection_summary",priority:0};
    if(name==="source-before.json.gz"||name==="source-after.json.gz")return {lane:"all21",artifact:null,format:"gzip",originalMax:16*1024*1024,kind:"source_receipt",priority:5};
    const split=name.indexOf("/"),key=name.slice(0,split),relative=name.slice(split+1);
    need(split>0&&expected.byLane.has(key),"NAME_LANE");
    const lane=expected.byLane.get(key),evidence=lane.artifacts.find(x=>x.role==="evidence"&&x.state==="present");
    const base={lane:key,artifact:null,format:"gzip",originalMax:32*1024*1024,kind:"derived_receipt",priority:40};
    if(relative==="inspection.json.gz")return {...base,originalMax:16*1024*1024,kind:"lane_inspection",priority:10};
    if(relative==="original-job-log.utf8.txt.gz"){need(lane.original_log.state==="present","UNEXPECTED_LOG_EXPORT");return {...base,originalMax:16*1024*1024,kind:"original_job_log",priority:LANES[key].artifact_names.length?70:15};}
    if(relative==="original-log-excerpts.derived.json"){need(lane.original_log.state==="present","UNEXPECTED_LOG_EXCERPT");return {...base,format:"raw",kind:"derived_log_excerpts",priority:30};}
    if(relative==="evidence-all-members.json.gz"||relative==="candidate-package-all-members.json.gz"){
      const role=relative.startsWith("evidence-")?"evidence":"candidate-package",a=lane.artifacts.find(x=>x.role===role&&x.state==="present");
      need(a,"UNEXPECTED_MEMBER_MANIFEST");return {...base,artifact:a.id,kind:"member_manifest",priority:15};
    }
    need(evidence,"EXPORT_WITHOUT_PRESENT_EVIDENCE");
    base.artifact=evidence.id;
    if(relative==="all-original-xml.json.gz")return {...base,originalMax:16*1024*1024,kind:"derived_xml_inventory",priority:25};
    if(relative.startsWith("selected-original-pngs/")){
      const member=relative.slice("selected-original-pngs/".length);
      need(lane.portable_png_members.includes(member),"UNREVIEWED_PNG_NAME");
      return {...base,format:"png",originalMax:4000000,kind:"original_png_manual_candidate",priority:45,original_member:member};
    }
    if(relative.startsWith("derived-portable/")&&/\.(json|txt)\.gz$/.test(relative)){
      const inner=relative.slice("derived-portable/".length,-3),basename=inner.split("/").pop();
      return {...base,kind:"derived_replay_receipt",priority:["replay.json","replay-summary.json"].includes(basename)||basename.includes("source-binding")?20:40};
    }
    if(relative.startsWith("selected-originals/")&&relative.endsWith(".gz")){
      const member=relative.slice("selected-originals/".length,-3),basename=member.split("/").pop();safeName(member);
      need(/\.(json|xml)$/.test(member)||(basename.toLowerCase().includes("log")&&member.endsWith(".txt"))||basename.toLowerCase().includes("watchdog"),"UNREVIEWED_TEXT_FAMILY");
      return {...base,kind:"selected_original_text",original_member:member,priority:null};
    }
    fail("UNKNOWN_EXPORT_NAME");
  }
  function validateHeader(h,expected){
    keys(h,["schema","name","lane","artifact","helper_commit","source","payload","original","payload_format","transport_encoding"],"HEADER");
    const c=classify(h.name,expected);
    need(h.schema===1&&h.helper_commit===expected.helper_commit&&same(h.source,expected.spec.source),"HEADER_SOURCE");
    need(h.lane===c.lane&&h.artifact===c.artifact&&h.payload_format===c.format&&h.transport_encoding==="base64","HEADER_SCOPE");
    checkIdentity(h.payload,LIMITS.payloadTotal,"PAYLOAD");checkIdentity(h.original,c.originalMax,"ORIGINAL");
    if(c.format!=="gzip")need(same(h.payload,h.original),"RAW_OR_PNG_ORIGINAL_IDENTITY");
    if(c.kind==="original_job_log"){const log=expected.byLane.get(c.lane).original_log;need(same(h.original,{bytes:log.bytes,sha256:log.sha256,git_blob:log.git_blob}),"ORIGINAL_LOG_SPEC_IDENTITY");}
    return c;
  }
  function frameBytes(frame){
    need(object(frame)&&object(frame.header),"FRAME_REQUIRED");checkIdentity(frame.header.payload,LIMITS.payloadTotal,"FRAME_PAYLOAD");
    const decoded=decodeBase64Strict(frame.payload_base64,frame.header.payload.bytes,LIMITS.payloadTotal);
    need(same(identityBytes(decoded),frame.header.payload),"PAYLOAD_DIGEST");
    return decoded;
  }
  function validateSummary(summary,expected){
    keys(summary,["schema","kind","inspection_complete","native_acceptance_granted","source","helper_commit","case_inventory_review_blob","mandatory_leaf_count","root_workflow_count","original_job_conclusions","inspection_results","source_checkout_clean_before_and_after","original_actions_log_requests","spec","scope"],"SUMMARY");
    const spec=expected.spec;
    need(summary.schema===1&&summary.kind==="fixed_final21_original_evidence_inspection_only"&&summary.native_acceptance_granted===false&&summary.helper_commit===expected.helper_commit,"SUMMARY_KIND");
    need(same(summary.source,spec.source)&&same(summary.spec,spec)&&summary.case_inventory_review_blob===spec.case_inventory_review_blob,"SUMMARY_EXPECTATION");
    need(summary.mandatory_leaf_count===21&&summary.root_workflow_count===8&&summary.original_actions_log_requests===0&&same(summary.scope,SUMMARY_SCOPE),"SUMMARY_SCOPE");
    need(typeof summary.inspection_complete==="boolean"&&typeof summary.source_checkout_clean_before_and_after==="boolean","SUMMARY_COMPLETION_TYPE");
    const conclusions={};for(const lane of spec.lanes)conclusions[lane.key]=lane.job_conclusion;
    need(same(summary.original_job_conclusions,conclusions),"ORIGINAL_CONCLUSIONS");
    need(Array.isArray(summary.inspection_results)&&summary.inspection_results.length===21,"SUMMARY_LANES");
    const seen=new Set();
    for(const [resultIndex,r] of summary.inspection_results.entries()){
      keys(r,["lane","inspection_complete","log_custody_complete","error_type","reason","artifact_replays"],"LANE_SUMMARY");
      need(expected.byLane.has(r.lane)&&r.lane===spec.lanes[resultIndex].key&&!seen.has(r.lane)&&typeof r.inspection_complete==="boolean","LANE_SUMMARY_ID");seen.add(r.lane);
      need(r.log_custody_complete===null||typeof r.log_custody_complete==="boolean","LOG_CUSTODY_TYPE");
      need((r.error_type===null||typeof r.error_type==="string")&&(r.reason===null||typeof r.reason==="string"),"LANE_ERROR_TYPE");
      const lane=expected.byLane.get(r.lane);need(Array.isArray(r.artifact_replays)&&r.artifact_replays.length<=lane.artifacts.length,"LANE_ARTIFACTS");
      if(r.inspection_complete)need(r.artifact_replays.length===lane.artifacts.length,"COMPLETE_ARTIFACT_SLOTS");
      const roles=new Set();
      for(const a of r.artifact_replays){
        keys(a,["role","state","zip","replay_status"],"ARTIFACT_REPLAY");const original=lane.artifacts.find(x=>x.role===a.role);
        need(original&&!roles.has(a.role)&&a.state===original.state,"ARTIFACT_REPLAY_ROLE");roles.add(a.role);
        need(a.replay_status===null||["passed","failed"].includes(a.replay_status),"REPLAY_STATUS");
        if(a.zip!==null){checkIdentity(a.zip,512*1024*1024,"ZIP_RECEIPT");need(original.state==="present"&&a.zip.bytes===original.bytes&&a.zip.sha256===original.sha256,"ZIP_SPEC_BINDING");}
        if(a.state==="absent")need(a.zip===null&&a.replay_status===null,"ABSENT_ARTIFACT_REPLAY");
        if(a.role==="candidate-package")need(a.replay_status===null,"PACKAGE_IS_NOT_NATIVE_REPLAY");
      }
    }
    need(summary.inspection_complete===(summary.source_checkout_clean_before_and_after&&summary.inspection_results.every(x=>x.inspection_complete)),"INSPECTION_COMPLETION_RELATION");
    return conclusions;
  }
  function parseHostedLog(log,argument){
    need(typeof log==="string"&&log.length<=LIMITS.logBytes,"LOG_CHARACTER_BOUND");need(utf8Length(log)<=LIMITS.logBytes,"LOG_BYTE_BOUND");
    const expected=validateExpected(argument),lines=log.split("\n");need(lines.length<=LIMITS.logLines,"LOG_LINE_BOUND");
    const frames=new Map(),omissions=new Map(),indexItems=[];let current=null,consumed=0,pngBytes=0,metadata=0,index=null,scope=null;
    const stamp=/^\uFEFF?\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01])T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?Z /;
    function addMetadata(body){metadata+=utf8Length(body+"\n");need(metadata<=LIMITS.metadataBytes,"FRAMING_METADATA_BOUND");}
    function recordJson(body,prefix){const raw=body.slice(prefix.length),value=strictJson(raw,LIMITS.headerChars);need(asciiJson(value,false,true)===raw,"NONCANONICAL_METADATA_JSON");return value;}
    function uniqueName(name){need(!frames.has(name)&&!omissions.has(name),"DUPLICATE_EXPORT_NAME");}
    for(let i=0;i<lines.length;i++){
      let line=lines[i];if(line.endsWith("\r"))line=line.slice(0,-1);const timestamp=stamp.exec(line),body=timestamp?line.slice(timestamp[0].length):line;
      if(body.startsWith("HG_FINAL21_INSPECTION_FAILED ")){need(timestamp,"MARKER_TIMESTAMP");fail("HOST_INSPECTION_FAILED");}
      if(body.startsWith("HG_FINAL21_BASE64_BEGIN ")){
        need(timestamp&&!current&&!index&&!scope,"BEGIN_ORDER_OR_TIMESTAMP");
        const h=recordJson(body,"HG_FINAL21_BASE64_BEGIN "),c=validateHeader(h,expected);uniqueName(h.name);
        need(frames.size+omissions.size<LIMITS.frames,"VISIBLE_CANDIDATE_COUNT");need(frames.size||omissions.size||h.name==="inspection-summary.json","MISSING_FIRST_SUMMARY");
        need(consumed+h.payload.bytes<=LIMITS.payloadTotal,"AGGREGATE_PAYLOAD_BOUND");
        if(c.format==="png")need(pngBytes+h.payload.bytes<=LIMITS.pngBytes,"PNG_AGGREGATE_BOUND");
        consumed+=h.payload.bytes;if(c.format==="png")pngBytes+=h.payload.bytes;addMetadata(body);
        current={header:h,classification:c,chunks:[],encoded:0,last:null,start:i+1};continue;
      }
      if(body.startsWith("HG_FINAL21_BASE64_END ")){
        need(timestamp&&current&&!index&&!scope,"END_WITHOUT_BEGIN");
        const e=recordJson(body,"HG_FINAL21_BASE64_END ");keys(e,["name","bytes","sha256","git_blob","lane","artifact"],"END");
        const h=current.header;need(e.name===h.name&&e.lane===h.lane&&e.artifact===h.artifact&&same({bytes:e.bytes,sha256:e.sha256,git_blob:e.git_blob},h.payload),"END_HEADER_MISMATCH");addMetadata(body);
        const frame={header:h,end:e,payload_base64:current.chunks.join(""),start_line:current.start,end_line:i+1,payload_verified:true,original_bytes_verified:h.payload_format!=="gzip",kind:current.classification.kind,source_role:h.lane==="all21"?"all_roles":sourceRole(h.lane,expected.spec)};
        const raw=frameBytes(frame);
        if(h.payload_format==="png")need(raw.length>=8&&[137,80,78,71,13,10,26,10].every((v,j)=>raw[j]===v),"PNG_SIGNATURE");
        if(h.payload_format==="gzip")need(raw.length>=20&&raw[0]===31&&raw[1]===139&&raw[2]===8&&raw[3]===0,"GZIP_PROFILE");
        frames.set(h.name,frame);indexItems.push({name:h.name,status:"framed",payload:orderedIdentity(h.payload),readback_completion_requires_matching_end_marker_and_independent_hash:true});current=null;continue;
      }
      if(body.startsWith("HG_FINAL21_PORTABLE_OMITTED ")){
        need(timestamp&&!current&&!index&&!scope&&frames.has("inspection-summary.json"),"OMISSION_ORDER_OR_TIMESTAMP");
        need(frames.size+omissions.size<LIMITS.frames,"VISIBLE_CANDIDATE_COUNT");
        const row=recordJson(body,"HG_FINAL21_PORTABLE_OMITTED ");keys(row,["name","status","reason","payload"],"OMISSION");uniqueName(row.name);
        const c=classify(row.name,expected);checkIdentity(row.payload,64*1024*1024,"OMITTED_PAYLOAD");need(row.status==="omitted","OMISSION_STATUS");
        need(["aggregate4MiB_payload_budget","aggregate2MiB_original_png_budget","aggregate1MiB_framing_metadata_budget"].includes(row.reason),"OMISSION_REASON");
        if(row.reason==="aggregate4MiB_payload_budget")need(consumed+row.payload.bytes>LIMITS.payloadTotal,"FALSE_PAYLOAD_OMISSION");
        else {need(consumed+row.payload.bytes<=LIMITS.payloadTotal,"OMISSION_REASON_ORDER");if(row.reason==="aggregate2MiB_original_png_budget")need(c.format==="png"&&pngBytes+row.payload.bytes>LIMITS.pngBytes,"FALSE_PNG_OMISSION");else need(c.format!=="png"||pngBytes+row.payload.bytes<=LIMITS.pngBytes,"OMISSION_REASON_ORDER");}
        addMetadata(body);omissions.set(row.name,{...row,line:i+1,classification:c,reason_is_hosted_emission_record:true});indexItems.push({name:row.name,status:"omitted",reason:row.reason,payload:orderedIdentity(row.payload),omission_record_logged:true});continue;
      }
      if(body.startsWith("HG_FINAL21_PORTABLE_INDEX ")){
        need(timestamp&&!current&&!index&&!scope,"INDEX_ORDER_OR_TIMESTAMP");index=recordJson(body,"HG_FINAL21_PORTABLE_INDEX ");
        keys(index,["identity","items","framed_items","omitted_items","omission_records_not_logged","payload_bytes","framing_metadata_bytes"],"INDEX");
        checkIdentity(index.identity,8*1024*1024,"INDEX_IDENTITY");
        for(const k of ["items","framed_items","omitted_items","omission_records_not_logged"])int(index[k],0,LIMITS.inventoryItems,"INDEX_COUNT");
        need(index.framed_items===frames.size&&index.framed_items<=LIMITS.frames&&index.omitted_items===omissions.size+index.omission_records_not_logged&&index.items===index.framed_items+index.omitted_items,"INDEX_COUNTS");
        need(index.payload_bytes===consumed&&index.framing_metadata_bytes===metadata,"INDEX_BUDGET_TOTALS");continue;
      }
      if(body.startsWith("HG_FINAL21_INSPECTION_SCOPE ")){
        need(timestamp&&!current&&index&&!scope,"SCOPE_ORDER_OR_TIMESTAMP");scope=recordJson(body,"HG_FINAL21_INSPECTION_SCOPE ");
        keys(scope,["inspection_complete","native_acceptance_granted","original_conclusions","lanes"],"SCOPE");continue;
      }
      if(current){
        need(timestamp&&body.length>0&&body.length<=1024&&/^[A-Za-z0-9+/]+={0,2}$/.test(body),"INVALID_BASE64_LINE");
        if(current.last!==null)need(current.last===1024&&!current.chunks[current.chunks.length-1].endsWith("="),"NONFINAL_BASE64_CHUNK");
        current.chunks.push(body);current.last=body.length;current.encoded+=body.length;
        need(current.encoded<=4*Math.ceil(current.header.payload.bytes/3),"BASE64_LENGTH_BOUND");continue;
      }
      need(!/^HG_FINAL21_/.test(body),"UNKNOWN_OR_MALFORMED_MARKER");
    }
    need(!current,"TRUNCATED_FRAME_MISSING_END");need(index&&scope&&frames.has("inspection-summary.json"),"MISSING_SUMMARY_INDEX_OR_SCOPE");
    const summary=strictJson(decodeUtf8Strict(frameBytes(frames.get("inspection-summary.json")),LIMITS.payloadTotal),LIMITS.payloadTotal);
    const conclusions=validateSummary(summary,expected);
    need(scope.inspection_complete===summary.inspection_complete&&scope.native_acceptance_granted===false&&scope.lanes===21&&same(scope.original_conclusions,conclusions),"FINAL_SCOPE_MISMATCH");
    for(const name of ["source-before.json.gz","source-after.json.gz",...expected.spec.lanes.map(x=>x.key+"/inspection.json.gz")])need(frames.has(name)||omissions.has(name),"MISSING_MANDATORY_PORTABLE_RECEIPT");
    let reconstructed=null;
    if(index.omission_records_not_logged===0){
      reconstructed={schema:1,payload_bytes:consumed,framing_metadata_bytes:metadata,original_png_payload_bytes:pngBytes,framed_items:frames.size,items:indexItems,portable_candidates_limit:512,framing_metadata_limit_bytes:LIMITS.metadataBytes,scope:INDEX_SCOPE};
      need(same(identityBytes(encodeUtf8Strict(asciiJson(reconstructed,true,false)+"\n")),index.identity),"RECONSTRUCTED_INDEX_DIGEST");
    }
    return {schema:1,kind:"verified_final21_framed_transport_only",writer_script_git_blob:WRITER_SCRIPT,
      helper_commit:expected.helper_commit,spec:expected.spec,summary,scope,frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),
      index,index_body_independently_reconstructed:reconstructed!==null,index_contents:reconstructed,unlogged_omission_count:index.omission_records_not_logged,
      framed_payload_bytes:consumed,original_png_payload_bytes:pngBytes,framing_metadata_bytes:metadata,framing_and_payload_hashes_verified:true,
      gzip_original_bytes_pending:Array.from(frames.values()).filter(x=>x.header.payload_format==="gzip").map(x=>x.header.name),
      original_zip_bytes_independently_verified_by_this_parser:false,native_acceptance_granted:false,manual_visual_acceptance:false,
      limitations:["Caller must bind the complete log to the actual helper job and reviewed helper commit/spec.",
        "Hosted inspection completion is distinct from native/source/release qualification and strict-replay success.",
        "Compressed payload hashes do not prove original bytes until separately decoded and verified.",
        "When unlogged omissions are reported, the full portable-index body remains unverified and no missing row is invented.",
        "PNG bytes are unchanged optional manual-review candidates; this parser checks custody/signature, not image content or visual acceptance."]};
  }
  function verifyGzipOriginal(frame,decoded){
    need(frame&&frame.header&&frame.header.payload_format==="gzip","GZIP_FRAME_REQUIRED");frameBytes(frame);
    const raw=bytes(decoded);need(raw.length<=LIMITS.originalBytes,"GZIP_ORIGINAL_BOUND");
    checkIdentity(frame.header.original,LIMITS.originalBytes,"GZIP_ORIGINAL_IDENTITY");need(same(identityBytes(raw),frame.header.original),"GZIP_ORIGINAL_DIGEST");
    return {name:frame.header.name,original_identity:orderedIdentity(frame.header.original),original_bytes_verified:true,scope:"Caller supplied independently decoded original bytes; no decoder or native acceptance is supplied by this parser."};
  }
  function pngDataUrl(frame){
    need(frame&&frame.header&&frame.header.payload_format==="png"&&same(frame.header.payload,frame.header.original),"PNG_FRAME_REQUIRED");
    const raw=frameBytes(frame);need(raw.length>=8&&[137,80,78,71,13,10,26,10].every((v,i)=>raw[i]===v),"PNG_SIGNATURE");
    return "data:image/png;base64,"+frame.payload_base64;
  }
  return Object.freeze({parseHostedLog,frameBytes,verifyGzipOriginal,pngDataUrl,identityBytes,encodeUtf8Strict,decodeUtf8Strict,decodeBase64Strict,strictJson,limits:LIMITS});

})()

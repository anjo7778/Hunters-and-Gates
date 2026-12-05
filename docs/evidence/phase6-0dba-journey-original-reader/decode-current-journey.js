/* Pure-V8 fixed current-source journey custody decoder. No I/O, network, filesystem, JVM or native execution.
 * Derived from reviewed b57d52013ec1b093131186fb05b4357ebe69bc29; strict transport/hash/UTF-8/JSON primitives retained.
 * eval(source) returns a factory. Pass the exact reviewed gzip32 decodeGzipBounded implementation
 * from f4d735e47f3e25dec637b6d16be7045d6c1aac3a with pinned pako 1a98d5055b5c8a0c21914c063dfada51e235115f.
 * This decoder narrows the original report ceiling to 16 MiB; collector remains 8 MiB and portable payload 4 MiB.
 */
(function () {
"use strict";
function utf8(s){const a=[];for(const ch of s){let c=ch.codePointAt(0);if(c>=0xD800&&c<=0xDFFF)c=0xFFFD;if(c<128)a.push(c);else if(c<2048)a.push(192|(c>>6),128|(c&63));else if(c<65536)a.push(224|(c>>12),128|((c>>6)&63),128|(c&63));else a.push(240|(c>>18),128|((c>>12)&63),128|((c>>6)&63),128|(c&63));}return a;}
function padded(a){const b=Array.from(a),n=b.length;b.push(128);while(b.length%64!==56)b.push(0);const hi=Math.floor(n/536870912),lo=(n*8)>>>0;for(let s=24;s>=0;s-=8)b.push((hi>>>s)&255);for(let s=24;s>=0;s-=8)b.push((lo>>>s)&255);return b;}
function hex(h){return h.map(x=>(x>>>0).toString(16).padStart(8,"0")).join("");}
function sha1(a){const b=padded(a),h=[0x67452301,0xefcdab89,0x98badcfe,0x10325476,0xc3d2e1f0];const rol=(x,n)=>(x<<n)|(x>>>(32-n));for(let p=0;p<b.length;p+=64){const w=[];for(let i=0;i<16;i++)w[i]=(b[p+i*4]<<24)|(b[p+i*4+1]<<16)|(b[p+i*4+2]<<8)|b[p+i*4+3];for(let i=16;i<80;i++)w[i]=rol(w[i-3]^w[i-8]^w[i-14]^w[i-16],1);let[a0,b0,c,d,e]=h;for(let i=0;i<80;i++){let f,k;if(i<20){f=(b0&c)|(~b0&d);k=0x5a827999;}else if(i<40){f=b0^c^d;k=0x6ed9eba1;}else if(i<60){f=(b0&c)|(b0&d)|(c&d);k=0x8f1bbcdc;}else{f=b0^c^d;k=0xca62c1d6;}const t=(rol(a0,5)+f+e+k+w[i])|0;e=d;d=c;c=rol(b0,30);b0=a0;a0=t;}[a0,b0,c,d,e].forEach((v,i)=>h[i]=(h[i]+v)|0);}return hex(h);}
function sha256(a){const b=padded(a),h=[0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19],k=[0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2],rr=(x,n)=>(x>>>n)|(x<<(32-n));for(let p=0;p<b.length;p+=64){const w=[];for(let i=0;i<16;i++)w[i]=(b[p+i*4]<<24)|(b[p+i*4+1]<<16)|(b[p+i*4+2]<<8)|b[p+i*4+3];for(let i=16;i<64;i++){const x=w[i-15],y=w[i-2];w[i]=((rr(x,7)^rr(x,18)^(x>>>3))+w[i-16]+(rr(y,17)^rr(y,19)^(y>>>10))+w[i-7])|0;}let[a0,b0,c,d,e,f,g,hh]=h;for(let i=0;i<64;i++){const t1=(hh+(rr(e,6)^rr(e,11)^rr(e,25))+((e&f)^(~e&g))+k[i]+w[i])|0,t2=((rr(a0,2)^rr(a0,13)^rr(a0,22))+((a0&b0)^(a0&c)^(b0&c)))|0;hh=g;g=f;f=e;e=(d+t1)|0;d=c;c=b0;b0=a0;a0=(t1+t2)|0;}[a0,b0,c,d,e,f,g,hh].forEach((v,i)=>h[i]=(h[i]+v)|0);}return hex(h);}
function identity(s){const b=utf8(s);return {size_bytes:b.length,sha256:sha256(b),git_blob:sha1([...utf8("blob "+b.length+"\0"),...b])};}
function createCurrentJourneyOriginalDecoder(decodeGzipBounded) {
  "use strict";
  const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,jsonDepth:64,jsonNodes:100000,memberBytes:16*1024*1024,members:512,collectorBytes:8*1024*1024});
  if(typeof decodeGzipBounded!=="function")throw new Error("RAIL_READER_GZIP_DECODER_REQUIRED");
  const ORDER=["inspection.json","original-watchdog.txt","original-result.json.gz","report-sections.derived.json","collector-excerpts.derived.json","original-collector.log.txt.gz"];
  const ORIGINALS=[["result.json","original-result.json.gz",16*1024*1024],["diagnostic-watchdog-modern-smoke.txt","original-watchdog.txt",128*1024],["diagnostic-latest.log.txt","original-collector.log.txt.gz",8*1024*1024]];
  const CANONICAL={"tools/verify_modern_journeys.py":{"bytes":42972,"sha256":"59b0895b51af001d993a3b394a23487775798a43211e72838571a4b7bdf92840","git_blob":"1f477cf9b994b527462edb7785f4c31883420d8d"},"tools/verify_modern_smoke.py":{"bytes":15951,"sha256":"5e12129544e918e7f4f662e83b0d627309962f9ae530c4aafddded8491b47a04","git_blob":"ae496a0200738c546a8c8483b4f865632c81ba1b"},"tools/verify_client_smoke.py":{"bytes":154563,"sha256":"7b328680118caac573113de6127cfd2e3960e548da0ee61b1142f417548e32f3","git_blob":"bed659d55236c1bc7afaf86a434a92ac7ca7a156"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java":{"bytes":56655,"sha256":"ffa91a870ef9439ab7f33c518f675f8fd178f239cfd38853173beb013ab98f1e","git_blob":"5f88e379828f77953f1d3787cb11d54bd2a48624"},"addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java":{"bytes":18713,"sha256":"07c63eea51054225218e78b78440ae0667fdb807bf082edfb69479b113a18917","git_blob":"9f45488951617244f11d0ed01b9bdb815af89581"}};
  const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"d285f20293a1d60d08a8604749ab5467f4c59d6c","source_tree":"86a2c743b6e956c8dd612bd84610eecc2d14b7ae","event_head":"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b","base_commit":"86bfb6838065cc5703cf5fb989d1bc70b76e7c15","pull_request":206,"source_event":"pull_request","source_branch":"integration/phase6-native-closeout-20261204","source_workflow":".github/workflows/powers.yml","run_id":47420134157,"run_attempt":1,"run_conclusion":"failure","job_id":145346176085,"job_name":"modern-smoke / rendered-journeys","job_conclusion":"failure","artifact_id":15899196582,"artifact_name":"huntersgates-modern-journeys-d285f20293a1d60d08a8604749ab5467f4c59d6c","artifact_bytes":14491003,"artifact_sha256":"cfc8dca572a75198ccde6ed9d355654f10b94691123c272b6a0a5788c6823bdc","expected_seed":24,"expected_country_size":1024,"helper_branch":"diagnostic/phase6-0dba-journey-originals-20261204","original_full_job_log":{"git_blob":"fe3c538c70a87e575458c80cf81c68170f8d63b0","bytes":5109908,"sha256":"5a77c0b90e1844e92154bbd2e508588ec1d4243bc356707f1990a94b516f61ea","scope":"Already retrieved exactly once by the client evidence owner; declared provenance only. This inspector never requests that log.","retrieval_receipt_blob":"7a881c7cf0f0689a9ba8bd89c741368d4630af9e","lossless_chunk_manifest":"6512ce12dba10a9bd4cb3d30f835a1f80104a7c3"}};
  const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
  function fail(code){throw new Error("RAIL_READER_"+code);}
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
  function validateExpected(expected){
    need(object(expected)&&object(expected.originalSpec),"EXPECTED_SPEC_REQUIRED");
    const s=expected.originalSpec;
    need(s.ready===true&&same(s,{...FIXED_SPEC,ready:true}),"EXPECTED_FIXED_ORIGINAL_SPEC");
    need(typeof expected.inspectionCommit==="string"&&SHA1.test(expected.inspectionCommit),"EXPECTED_REVIEWED_HELPER");
    int(expected.inspectionRun,1,Number.MAX_SAFE_INTEGER,"EXPECTED_HELPER_RUN");
    int(expected.inspectionJob,1,Number.MAX_SAFE_INTEGER,"EXPECTED_HELPER_JOB");
    checkIdentity(expected.readerLog,LIMITS.logBytes,"EXPECTED_SAVED_READER_LOG");
    return s;
  }
  function validateHeader(h,s,omitted){
    keys(h,["schema","name","source","run","job","artifact","payload","original","payload_format","transport_encoding"].concat(omitted?["reason"]:[]),"FRAME_HEADER");
    need(h.schema===1&&ORDER.includes(h.name),"FRAME_NAME");
    need(h.source===s.source_commit&&h.run===s.run_id&&h.job===s.job_id&&h.artifact===s.artifact_id,"FRAME_SOURCE_BINDING");
    need(h.transport_encoding==="base64","FRAME_TRANSPORT");
    const gzip=h.name==="original-collector.log.txt.gz"||h.name==="original-result.json.gz";
    need(h.payload_format===(gzip?"gzip":"raw"),"FRAME_ENCODING");
    const max=h.name==="inspection.json"||h.name==="report-sections.derived.json"?LIMITS.summaryBytes:h.name==="original-watchdog.txt"?128*1024:h.name==="collector-excerpts.derived.json"?256*1024:LIMITS.payloadTotal;
    const originalMax=h.name==="original-result.json.gz"?LIMITS.memberBytes:h.name==="original-collector.log.txt.gz"?LIMITS.collectorBytes:max;
    checkIdentity(h.payload,max,"PAYLOAD_IDENTITY");checkIdentity(h.original,originalMax,"ORIGINAL_IDENTITY");
    if(!gzip)need(same(h.payload,h.original),"RAW_IDENTITY_DISAGREEMENT");
    if(omitted)need(h.reason==="aggregate_4MiB_payload_budget","OMISSION_REASON");
  }
  function frameBytes(frame){
    need(object(frame)&&object(frame.header)&&typeof frame.payload_base64==="string","FRAME_REQUIRED");
    const b=decodeBase64Strict(frame.payload_base64,frame.header.payload.bytes,LIMITS.payloadTotal);
    need(same(identityBytes(b),frame.header.payload),"FRAME_PAYLOAD_HASH");
    return b;
  }
  function reportBytesFromFrame(frame){
    need(frame&&frame.header&&frame.header.name==="original-result.json.gz"&&frame.header.payload_format==="gzip","REPORT_GZIP_FRAME_REQUIRED");
    checkIdentity(frame.header.original,LIMITS.memberBytes,"REPORT_ORIGINAL_BOUND");
    const raw=decodeGzipBounded(frameBytes(frame),frame.header.original);
    need(raw instanceof Uint8Array&&raw.length<=LIMITS.memberBytes&&same(identityBytes(raw),frame.header.original),"REPORT_GZIP_ORIGINAL_HASH");
    return raw;
  }
  function plannedExportOrder(summary){
    need(object(summary)&&Array.isArray(summary.selected_original_exports)&&summary.selected_original_exports.length===3,"EXPORT_PLAN_ROWS");
    const items=[];
    for(const [name,out] of [["diagnostic-watchdog-modern-smoke.txt","original-watchdog.txt"],["result.json","original-result.json.gz"],["diagnostic-latest.log.txt","original-collector.log.txt.gz"]]){
      const rows=summary.selected_original_exports.filter(x=>object(x)&&x.name===name);need(rows.length===1,"EXPORT_PLAN_ORIGINAL");
      need(["retained_in_inspection_artifact","missing","portable_omitted"].includes(rows[0].status),"EXPORT_PLAN_STATUS");
      if(rows[0].status==="retained_in_inspection_artifact"){
        if(out==="original-collector.log.txt.gz")items.push("collector-excerpts.derived.json");
        items.push(out);
      }
    }
    need(object(summary.report_sections)&&["complete_values_retained","omitted","unavailable"].includes(summary.report_sections.status),"EXPORT_PLAN_SECTIONS");
    if(summary.report_sections.status==="complete_values_retained")items.splice(Math.min(2,items.length),0,"report-sections.derived.json");
    return ["inspection.json",...items];
  }
  function validateReceipt(summary,s,expected,frames,omissions,scope){
    need(object(summary)&&summary.schema===1&&summary.kind==="original_modern_journey_custody_and_observation_only"&&summary.inspection_complete===true&&summary.native_acceptance_granted===false,"INSPECTION_RECEIPT");
    need(summary.source===s.source_commit&&summary.source_tree===s.source_tree&&summary.event_head===s.event_head&&summary.base_commit===s.base_commit&&summary.inspection_commit===expected.inspectionCommit&&same(summary.fixed_original_spec,s),"INSPECTION_SOURCE_BINDING");
    need(summary.original_job_conclusion===s.job_conclusion,"INSPECTION_JOB_CONCLUSION");
    need(Array.isArray(summary.original_steps)&&summary.original_steps.some(x=>x.number===7&&x.status==="completed"&&x.conclusion==="failure")&&summary.original_steps.some(x=>x.number===8&&x.status==="completed"&&x.conclusion==="skipped"),"ORIGINAL_RUNTIME_FAILURE_STRICT_SKIP");
    checkIdentity(summary.original_zip,128*1024*1024,"ZIP_RECEIPT_IDENTITY");
    need(summary.original_zip.bytes===s.artifact_bytes&&summary.original_zip.sha256===s.artifact_sha256,"ZIP_FIXED_IDENTITY");
    need(summary.original_zip_retained_in_inspection_artifact==="original.zip"&&summary.all_member_crcs_checked===true&&summary.all_original_member_hashes_unchanged_after_inspection===true&&summary.original_zip_hash_unchanged_after_inspection===true&&summary.source_checkout_clean_before_and_after===true,"INSPECTION_INVARIANT_CLAIMS");
    need(Array.isArray(summary.members)&&summary.members.length>0&&summary.members.length<=LIMITS.members,"MEMBER_RECEIPT_BOUND");
    const members=new Map(),folded=new Set();let expandedBytes=0;
    for(const m of summary.members){
      keys(m,["name","directory","crc32","bytes","sha256","git_blob"],"MEMBER_RECEIPT");
      need(typeof m.name==="string"&&typeof m.directory==="boolean"&&/^[0-9a-f]{8}$/.test(m.crc32||""),"MEMBER_RECEIPT_FIELDS");
      const p=m.name.endsWith("/")?m.name.slice(0,-1):m.name;
      need(p.length>0&&!p.startsWith("/")&&!/[\\:\u0000-\u001f\u007f]/.test(p)&&p.split("/").every(x=>x!==""&&x!=="."&&x!=="..")&&m.directory===m.name.endsWith("/"),"MEMBER_CANONICAL_NAME");
      need(!folded.has(m.name.toLowerCase()),"MEMBER_DUPLICATE");folded.add(m.name.toLowerCase());
      checkIdentity({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},LIMITS.memberBytes,"MEMBER_IDENTITY");
      if(m.directory)need(m.bytes===0&&m.crc32==="00000000","DIRECTORY_RECEIPT");
      expandedBytes+=m.bytes;need(expandedBytes<=512*1024*1024,"MEMBER_EXPANSION_BOUND");members.set(m.name,m);
    }
    need(Array.isArray(summary.canonical_collector_report_sources)&&summary.canonical_collector_report_sources.length===5,"CANONICAL_SOURCE_ROWS");
    const paths=new Set();for(const v of summary.canonical_collector_report_sources){need(object(v)&&CANONICAL[v.path]&&!paths.has(v.path),"CANONICAL_SOURCE_BINDING");need(same({bytes:v.bytes,sha256:v.sha256,git_blob:v.git_blob},CANONICAL[v.path]),"CANONICAL_SOURCE_IDENTITY");paths.add(v.path);}
    const replay=summary.strict_replay;
    keys(replay,["status","executed","scope"],"NO_REPLAY_RECEIPT");
    need(replay.status==="not_requested"&&replay.executed===false&&replay.scope==="No verifier, collector, native task or original job-log request is executed by this custody reader.","NO_REPLAY_CONTRACT");
    keys(scope,["native_acceptance_granted","original_job","strict_replay","archive","members"],"SCOPE");
    need(scope.native_acceptance_granted===false&&scope.original_job===s.job_conclusion&&scope.strict_replay==="not_requested"&&same(scope.archive,summary.original_zip)&&scope.members===summary.members.length,"SCOPE_RECEIPT_BINDING");
    need(summary.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PORTABLE_BUDGET_RECEIPT");
    need(Array.isArray(summary.selected_original_exports)&&summary.selected_original_exports.length===ORIGINALS.length,"SELECTED_ORIGINAL_ROWS");
    const expectedNames=new Set(["inspection.json"]),seenOriginal=new Set();
    for(const [name,out,limit]of ORIGINALS){
      const matches=summary.selected_original_exports.filter(x=>object(x)&&x.name===name);need(matches.length===1,"SELECTED_ORIGINAL_IDENTITY");
      const row=matches[0],m=members.get(name);seenOriginal.add(name);
      if(row.status==="missing"){keys(row,["name","status"],"MISSING_ROW");need(!m||m.directory,"MISSING_MEMBER_CONTRADICTION");continue;}
      if(row.status==="portable_omitted"){
        need(m&&!m.directory&&row.limit===limit&&row.retained_in_original_zip===true,"INDIVIDUAL_OMISSION");
        checkIdentity(row.original,LIMITS.memberBytes,"OMITTED_ORIGINAL_IDENTITY");need(same(row.original,{bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob}),"OMITTED_ORIGINAL_BINDING");
        if(row.reason==="individual_export_bound"){
          keys(row,["name","status","reason","original","limit","retained_in_original_zip"],"INDIVIDUAL_OMISSION_ROW");
          need(m.bytes>limit,"INDIVIDUAL_ORIGINAL_BOUND");
        }else{
          keys(row,["name","output","status","reason","original","limit","payload","payload_format","compressed_limit","retained_in_inspection_artifact","retained_in_original_zip"],"COMPRESSED_OMISSION_ROW");
          need(row.reason==="compressed_export_bound"&&out.endsWith(".gz")&&row.output===out&&m.bytes<=limit&&row.payload_format==="gzip"&&row.compressed_limit===LIMITS.payloadTotal&&row.retained_in_inspection_artifact===true,"COMPRESSED_OMISSION");
          checkIdentity(row.payload,LIMITS.memberBytes+65536,"OMITTED_COMPRESSED_IDENTITY");
          need(row.payload.bytes>LIMITS.payloadTotal,"COMPRESSED_OMISSION_BOUND");
        }
        continue;
      }
      keys(row,["name","output","original","payload","payload_format","status","portable_completion_requires_end_marker"],"RETAINED_ROW");
      need(row.status==="retained_in_inspection_artifact"&&m&&!m.directory&&row.output===out&&row.portable_completion_requires_end_marker===true,"RETAINED_ORIGINAL_ROW");
      checkIdentity(row.original,limit,"SELECTED_ORIGINAL_IDENTITY");checkIdentity(row.payload,LIMITS.payloadTotal,"SELECTED_PAYLOAD_IDENTITY");
      need(same(row.original,{bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob}),"ORIGINAL_MEMBER_HASH_BINDING");
      const entry=frames.get(out)||omissions.get(out);need(entry,"MISSING_DECLARED_EXPORT");
      const h=entry.header;need(same(row.original,h.original)&&same(row.payload,h.payload)&&row.payload_format===h.payload_format,"SELECTED_FRAME_BINDING");
      expectedNames.add(out);
      if(out==="original-collector.log.txt.gz")expectedNames.add("collector-excerpts.derived.json");
    }
    need(seenOriginal.size===3,"SELECTED_ORIGINAL_DUPLICATES");
    const sections=summary.report_sections;
    need(object(sections),"REPORT_SECTIONS_RECEIPT");
    if(sections.status==="complete_values_retained"){
      keys(sections,["status","output","identity","keys"],"REPORT_SECTIONS_RETAINED");
      need(sections.output==="report-sections.derived.json"&&same(sections.keys,["runtime_cost","memory","native_waits"]),"REPORT_SECTIONS_KEYS");
      checkIdentity(sections.identity,LIMITS.summaryBytes,"REPORT_SECTIONS_IDENTITY");
      const entry=frames.get(sections.output)||omissions.get(sections.output);need(entry&&same(entry.header.payload,sections.identity),"REPORT_SECTIONS_FRAME");
      expectedNames.add(sections.output);
    }else if(sections.status==="omitted"){
      keys(sections,["status","reason","bytes","all_original_values_remain_in_result_json"],"REPORT_SECTIONS_OMITTED");
      need(sections.reason==="individual_1MiB_derived_bound"&&sections.all_original_values_remain_in_result_json===true,"REPORT_SECTIONS_OMISSION");
      int(sections.bytes,LIMITS.summaryBytes+1,Number.MAX_SAFE_INTEGER,"REPORT_SECTIONS_OMITTED_BYTES");
    }else{
      keys(sections,["status","reason"],"REPORT_SECTIONS_UNAVAILABLE");
      need(sections.status==="unavailable"&&sections.reason==="original_report_not_parsed","REPORT_SECTIONS_UNAVAILABLE_REASON");
    }
    for(const name of expectedNames)need(frames.has(name)||omissions.has(name),"MISSING_EXPECTED_EXPORT");
    for(const name of [...frames.keys(),...omissions.keys()])need(expectedNames.has(name),"UNDECLARED_EXPORT");
    need(same(plannedExportOrder(summary),Array.from(expected.exportOrder)),"RECEIPT_EXACT_EXPORT_ORDER");
    let rawReport=null,reportParsed=false,derivedChecked=false,sourceMatches=null,reportOriginalVerified=false;
    let reportParse={state:"not_transported",scope:"Complete original report remains in the retained original ZIP or explicitly omitted gzip payload."};
    const reportMember=members.get("result.json"),reportSummary=summary.original_result_summary;
    need(object(reportSummary)&&typeof reportSummary.present==="boolean"&&reportSummary.present===Boolean(reportMember&&!reportMember.directory),"REPORT_PRESENCE_RECEIPT");
    if(frames.has("original-result.json.gz")){
      const reportBytes=reportBytesFromFrame(frames.get("original-result.json.gz"));reportOriginalVerified=true;
      try{
        rawReport=strictJson(decodeUtf8Strict(reportBytes,LIMITS.memberBytes),LIMITS.memberBytes);need(object(rawReport),"ORIGINAL_REPORT_OBJECT");
        reportParse={state:"strict_utf8_json_parsed",gzip_original_bytes_verified:true,unrelated_numbers_rewritten:false};
      }catch(error){
        rawReport=null;reportParse={state:"strict_parse_unavailable",reason:String(error.message).slice(0,180),gzip_original_bytes_verified:true,raw_bytes_retained:true,scope:"Exact lossless original bytes passed. Strict JSON/UTF-8 limits remain unchanged; no permissive number or text conversion was substituted."};
      }
      if(rawReport!==null){
        const reportId={bytes:reportMember.bytes,sha256:reportMember.sha256,git_blob:reportMember.git_blob};
        need(!Object.prototype.hasOwnProperty.call(reportSummary,"summary_unavailable")&&same(reportSummary.original_report_identity,reportId),"REPORT_SUMMARY_IDENTITY");
        for(const key of ["schema","status","source_commit","recorded_at","current_step","error","watchdog"])need(same(reportSummary[key],Object.prototype.hasOwnProperty.call(rawReport,key)?rawReport[key]:null),"REPORT_SUMMARY_VALUE_"+key);
        sourceMatches=rawReport.source_commit===s.source_commit;need(reportSummary.source_matches===sourceMatches,"REPORT_SOURCE_MATCH_CLAIM");reportParsed=true;
        need(sections.status!=="unavailable","PARSED_REPORT_SECTIONS_CONTRADICTION");
      }
    }
    if(frames.has("report-sections.derived.json")){
      const derived=strictJson(decodeUtf8Strict(frameBytes(frames.get("report-sections.derived.json")),LIMITS.summaryBytes),LIMITS.summaryBytes);
      keys(derived,["schema","kind","source","original_member","original_identity","scope","sections"],"DERIVED_SECTION_ROOT");
      need(derived.schema===1&&derived.kind==="derived_complete_original_report_sections"&&derived.source===s.source_commit&&derived.original_member==="result.json"&&reportMember&&!reportMember.directory,"DERIVED_SECTION_SOURCE");
      need(same(derived.original_identity,{bytes:reportMember.bytes,sha256:reportMember.sha256,git_blob:reportMember.git_blob}),"DERIVED_SECTION_ORIGINAL_IDENTITY");
      keys(derived.sections,["runtime_cost","memory","native_waits"],"DERIVED_SECTIONS");
      for(const key of ["runtime_cost","memory","native_waits"]){
        const d=derived.sections[key];keys(d,["json_pointer","present","value"],"DERIVED_SECTION");
        need(d.json_pointer==="/"+key&&typeof d.present==="boolean","DERIVED_SECTION_POINTER");
        if(!d.present)need(d.value===null,"ABSENT_SECTION_HAS_VALUE");
        if(reportParsed){const present=Object.prototype.hasOwnProperty.call(rawReport,key);need(d.present===present&&same(d.value,present?rawReport[key]:null),"DERIVED_SECTION_COMPLETE_VALUE_"+key);}
      }
      derivedChecked=reportParsed;
    }
    if(frames.has("collector-excerpts.derived.json")){
      const e=strictJson(decodeUtf8Strict(frameBytes(frames.get("collector-excerpts.derived.json")),256*1024),256*1024);
      const m=members.get("diagnostic-latest.log.txt");
      need(object(e)&&e.schema===1&&e.kind==="derived_bounded_original_collector_excerpts"&&e.source===s.source_commit&&e.original_member==="diagnostic-latest.log.txt"&&m&&!m.directory,"EXCERPT_SOURCE");
      need(same(e.original_identity,{bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob}),"EXCERPT_ORIGINAL_IDENTITY");
      need(Array.isArray(e.first)&&e.first.length<=8&&Array.isArray(e.last)&&e.last.length<=40,"EXCERPT_ROW_CAP");
      let firstBytes=0,lastBytes=0;const allRows=[],seenLines=new Set();
      for(const [group,list]of [["first",e.first],["last",e.last]]){
      let previousLine=0,previousEnd=0;
      for(const row of list){
        need(object(row)&&typeof row.text==="string","EXCERPT_ROW");
        int(row.line,1,Number.MAX_SAFE_INTEGER,"EXCERPT_LINE");int(row.byte_start,0,m.bytes,"EXCERPT_OFFSET");int(row.byte_end_exclusive,1,m.bytes,"EXCERPT_END");
        const raw=encodeUtf8Strict(row.text);need(raw.length<=8192&&row.byte_end_exclusive-row.byte_start===raw.length&&row.line>previousLine&&row.byte_start>=previousEnd,"EXCERPT_ORDER_OR_SIZE");
        checkIdentity(row.original_line_identity,8192,"EXCERPT_LINE_IDENTITY");need(same(identityBytes(raw),row.original_line_identity),"EXCERPT_LINE_HASH");
        need(!seenLines.has(row.line),"EXCERPT_DUPLICATE_LINE");seenLines.add(row.line);allRows.push(row);
        previousLine=row.line;previousEnd=row.byte_end_exclusive;if(group==="first")firstBytes+=raw.length;else lastBytes+=raw.length;
      }}
      allRows.sort((a,b)=>a.byte_start-b.byte_start);
      for(let i=1;i<allRows.length;i++)need(allRows[i].byte_start>=allRows[i-1].byte_end_exclusive&&allRows[i].line>allRows[i-1].line,"EXCERPT_CROSS_GROUP_OVERLAP");
      for(const k of ["matching_lines","omitted_long_or_non_utf8_lines","evicted_tail_lines"])int(e[k],0,Number.MAX_SAFE_INTEGER,"EXCERPT_COUNT");
      need(e.matching_lines===allRows.length+e.omitted_long_or_non_utf8_lines+e.evicted_tail_lines,"EXCERPT_COUNT_COHERENCE");
      need(firstBytes<=16*1024&&lastBytes<=48*1024,"EXCERPT_TOTAL_BOUND");
    }
    return {strict_replay_status:"not_requested",original_job_conclusion:s.job_conclusion,expected_names:plannedExportOrder(summary),original_report_parsed:reportParsed,original_report_source_matches:sourceMatches,original_report_bytes_verified:reportOriginalVerified,original_report_parse:reportParse,derived_sections_against_raw_report_verified:derivedChecked,gzip_original_bytes_pending:frames.has("original-collector.log.txt.gz")?["original-collector.log.txt.gz"]:[]};
  }
  function parseHostedLog(log,expected){
    need(typeof log==="string"&&log.length<=LIMITS.logBytes,"LOG_CHARACTER_BOUND");
    need(utf8Length(log)<=LIMITS.logBytes,"LOG_BYTE_BOUND");
    const s=validateExpected(expected);need(same(identityBytes(encodeUtf8Strict(log)),expected.readerLog),"SAVED_READER_LOG_IDENTITY");
    const lines=log.split("\n");need(lines.length<=LIMITS.logLines,"LOG_LINE_BOUND");
    const frames=new Map(),omissions=new Map();let current=null,consumed=0,lastRank=-1,scope=null,scopeLine=null,expectedOrder=null,earlySummary=null;
    function headerLine(text,omitted,lineNumber){
      const h=strictJson(text,LIMITS.headerChars);validateHeader(h,s,omitted);
      const rank=(expectedOrder||["inspection.json"]).indexOf(h.name);need(rank>=0&&rank>lastRank&&!frames.has(h.name)&&!omissions.has(h.name),"DUPLICATE_OR_OUT_OF_ORDER_EXPORT");
      need(scope!==null,"MISSING_SCOPE_BEFORE_EXPORT");lastRank=rank;
      if(omitted){need(h.name!=="inspection.json"&&consumed+h.payload.bytes>LIMITS.payloadTotal,"INVALID_AGGREGATE_OMISSION");omissions.set(h.name,{header:h,line:lineNumber});}
      else{
        need(frames.size||omissions.size||h.name==="inspection.json","MISSING_FIRST_INSPECTION_FRAME");
        need(consumed+h.payload.bytes<=LIMITS.payloadTotal,"AGGREGATE_PAYLOAD_BOUND");consumed+=h.payload.bytes;
        current={header:h,chunks:[],encodedChars:0,lastChunkLength:null,startLine:lineNumber};
      }
    }
    const stamp=/^(?:\uFEFF)?\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01])T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?Z /;
    for(let i=0;i<lines.length;i++){
      let line=lines[i];if(line.endsWith("\r"))line=line.slice(0,-1);
      const match=stamp.exec(line),body=match?line.slice(match[0].length):line;
      if(body.startsWith("HG_RAIL_INSPECTION_FAILED ")){need(match,"MARKER_TIMESTAMP");fail("HOST_INSPECTION_FAILED");}
      if(body.startsWith("HG_RAIL_INSPECTION_SCOPE ")){
        need(match&&!current&&!scope&&frames.size===0&&omissions.size===0,"SCOPE_ORDER_OR_DUPLICATE");
        scope=strictJson(body.slice("HG_RAIL_INSPECTION_SCOPE ".length),LIMITS.headerChars);scopeLine=i+1;continue;
      }
      if(body.startsWith("HG_RAIL_ORIGINAL_BASE64_BEGIN ")){
        need(match&&!current,"BEGIN_WITHOUT_TIMESTAMP_OR_NESTED");headerLine(body.slice("HG_RAIL_ORIGINAL_BASE64_BEGIN ".length),false,i+1);continue;
      }
      if(body.startsWith("HG_RAIL_ORIGINAL_PORTABLE_OMITTED ")){
        need(match&&!current,"OMISSION_WITHOUT_TIMESTAMP_OR_NESTED");headerLine(body.slice("HG_RAIL_ORIGINAL_PORTABLE_OMITTED ".length),true,i+1);continue;
      }
      if(body.startsWith("HG_RAIL_ORIGINAL_BASE64_END ")){
        need(match&&current,"END_WITHOUT_OPEN_FRAME");const end=strictJson(body.slice("HG_RAIL_ORIGINAL_BASE64_END ".length),LIMITS.headerChars);
        keys(end,["name","bytes","sha256","git_blob","artifact"],"END_METADATA");
        need(end.name===current.header.name&&end.artifact===s.artifact_id&&end.bytes===current.header.payload.bytes&&end.sha256===current.header.payload.sha256&&end.git_blob===current.header.payload.git_blob,"END_HEADER_DISAGREEMENT");
        const b64=current.chunks.join(""),decoded=decodeBase64Strict(b64,current.header.payload.bytes,LIMITS.payloadTotal);
        need(same(identityBytes(decoded),current.header.payload),"PAYLOAD_DIGEST_DISAGREEMENT");
        frames.set(end.name,{header:current.header,end,payload_base64:b64,start_line:current.startLine,end_line:i+1,payload_verified:true,header_original_bytes_verified:current.header.payload_format==="raw"});
        if(end.name==="inspection.json"){earlySummary=strictJson(decodeUtf8Strict(decoded,LIMITS.summaryBytes),LIMITS.summaryBytes);expectedOrder=plannedExportOrder(earlySummary);}
        current=null;continue;
      }
      if(current){
        need(match&&body.length>0&&body.length<=1024&&/^[A-Za-z0-9+/]+={0,2}$/.test(body),"INVALID_FRAME_BODY_LINE");
        if(current.lastChunkLength!==null)need(current.lastChunkLength===1024,"NONFINAL_SHORT_BASE64_LINE");
        current.chunks.push(body);current.lastChunkLength=body.length;current.encodedChars+=body.length;
        need(current.encodedChars<=4*Math.ceil(current.header.payload.bytes/3),"FRAME_BODY_EXCEEDS_DECLARED_LENGTH");continue;
      }
      need(!/^HG_RAIL_(?:ORIGINAL_|INSPECTION_)/.test(body),"UNKNOWN_OR_MALFORMED_MARKER");
    }
    need(current===null,"TRUNCATED_FRAME_MISSING_END");need(scope!==null&&frames.has("inspection.json"),"MISSING_REQUIRED_INSPECTION");
    const summary=earlySummary;need(summary&&expectedOrder,"MISSING_VERIFIED_EXPORT_PLAN");
    const facts=validateReceipt(summary,s,{...expected,exportOrder:expectedOrder},frames,omissions,scope);
    return {schema:1,kind:"verified_current_journey_original_transport",native_acceptance_granted:false,
      reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
      reader_job_binding_scope:"Actual helper terminal metadata, reviewed commit and original-log custody are independently supplied by the caller; numeric helper job IDs do not occur in payload frames.",
      inspection:summary,scope,scope_line:scopeLine,frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),
      payload_bytes:consumed,expected_export_names:facts.expected_names,
      original_job_conclusion:facts.original_job_conclusion,strict_replay_status:facts.strict_replay_status,
      original_report_parsed:facts.original_report_parsed,original_report_source_matches:facts.original_report_source_matches,
      original_report_bytes_verified:facts.original_report_bytes_verified,original_report_parse:facts.original_report_parse,
      derived_sections_against_raw_report_verified:facts.derived_sections_against_raw_report_verified,
      framing_and_payload_hashes_verified:true,all_declared_exports_accounted_for:true,
      gzip_original_bytes_pending:facts.gzip_original_bytes_pending,
      original_zip_bytes_independently_verified_by_this_parser:false,
      limitations:["Caller must independently bind this complete log to the actual reader job and reviewed inspection commit.","A complete framed readback can explicitly omit a payload; it is not a claim that every original was transported.","The report gzip original is verified with the caller-supplied reviewed bounded decoder; collector decompression remains pending until verifyGzipOriginal receives independently decoded bytes.","The original ZIP/CRC verification is a hosted-reader receipt, not a duplicate ZIP inspection by this parser.","Missing, omitted or strictly unparseable reports/sections remain unavailable for semantic comparison; derived section comparison is true only when the complete original report and derivative were both verified.","No native/runtime/source acceptance is granted, and this custody-only reader executes no strict verifier."]};
  }
  function verifyGzipOriginal(frame,decoded){
    need(frame&&frame.header&&frame.header.payload_format==="gzip"&&frame.header.name==="original-collector.log.txt.gz","GZIP_FRAME_REQUIRED");frameBytes(frame);
    const raw=bytes(decoded);need(raw.length<=LIMITS.collectorBytes,"GZIP_ORIGINAL_BOUND");
    need(same(identityBytes(raw),frame.header.original),"GZIP_ORIGINAL_DIGEST");
    return {schema:1,name:frame.header.name,original_identity:identityBytes(raw),original_bytes_verified:true,scope:"Caller supplied independently decompressed bytes; this function does not implement or claim a gzip decoder."};
  }
  function verifyCollectorExcerpt(excerptFrame,decodedCollector){
    need(excerptFrame&&excerptFrame.header&&excerptFrame.header.name==="collector-excerpts.derived.json","EXCERPT_FRAME_REQUIRED");
    const raw=bytes(decodedCollector);need(raw.length<=LIMITS.collectorBytes,"EXCERPT_COLLECTOR_BOUND");
    const e=strictJson(decodeUtf8Strict(frameBytes(excerptFrame),256*1024),256*1024);need(same(identityBytes(raw),e.original_identity),"EXCERPT_COLLECTOR_HASH");
    let count=0;for(const row of [...e.first,...e.last]){
      const line=encodeUtf8Strict(row.text),part=raw.subarray(row.byte_start,row.byte_end_exclusive);
      need(part.length===line.length&&part.every((x,i)=>x===line[i]),"EXCERPT_ORIGINAL_SLICE_DISAGREEMENT");count++;
    }
    return {schema:1,verified_original_byte_slices:count,original_identity:identityBytes(raw),scope:"Exact byte offsets/content checked; no new native observation or causal attribution."};
  }
  function originalReportBytes(parsed){
    need(parsed&&parsed.kind==="verified_current_journey_original_transport"&&Array.isArray(parsed.frames),"PARSED_RESULT_REQUIRED");
    const frame=parsed.frames.find(x=>x.header.name==="original-result.json.gz");need(frame,"REPORT_NOT_TRANSPORTED");
    return reportBytesFromFrame(frame);
  }
  return Object.freeze({parseHostedLog,decodeBase64Strict,decodeUtf8Strict,encodeUtf8Strict,identityBytes,strictJson,frameBytes,verifyGzipOriginal,verifyCollectorExcerpt,originalReportBytes,limits:LIMITS,gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"});
}
return createCurrentJourneyOriginalDecoder;
})()

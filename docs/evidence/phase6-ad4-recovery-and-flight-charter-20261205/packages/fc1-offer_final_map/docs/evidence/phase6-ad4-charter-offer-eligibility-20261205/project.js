function projectOfferEligibility(source,originalRaw,escaped,H){
 const original=JSON.parse(originalRaw);
 const columns=name=>{const m=source.match(new RegExp('out\\.put\\("'+name+'",List\\.of\\(([^;]+)\\)\\);'));if(!m)throw Error(name);return Array.from(m[1].matchAll(/"([^"]*)"/g),v=>v[1]);};
 const literal=name=>{const m=source.match(new RegExp('out\\.put\\("'+name+'","([^"]*)"\\);'));if(!m)throw Error(name);return m[1];};
 const maximum="9223372036854775807",minimum="-9223372036854775808";
 const value=["normal",7,minimum,[(escaped?"\u0000":"Z").repeat(48),2147483599],Array(10).fill(65535),false,false];
 const additions={eligibility:[["9223372036854775806",maximum,value],[maximum,maximum,value]],
  eligibility_unavailable:maximum,
  eligibility_columns:columns("eligibility_columns"),
  eligibility_value_columns:columns("eligibility_value_columns"),
  eligibility_return_sites:literal("eligibility_return_sites"),
  eligibility_count_columns:literal("eligibility_count_columns"),
  eligibility_scope:literal("eligibility_scope")};
 const next={};for(const [key,v]of Object.entries(original)){next[key]=v;if(key==="offers")Object.assign(next,additions);}
 for(const key of Object.keys(additions))if(!(key in next))throw Error("missing added key");
 const inverse={};for(const [key,v]of Object.entries(next))if(!(key in additions))inverse[key]=v;
 if(JSON.stringify(inverse)!==JSON.stringify(original))throw Error("old value lost");
 const raw=JSON.stringify(next),identity=H.identity(raw),lines=raw.split("\n").length;
 const refused=identity.size_bytes>8192||lines>512;
 const refusal={schema:1,serialization_refused:true,original_bytes:identity.size_bytes,original_lines:lines,
  byte_limit:8192,line_limit:512,step:original.step,publication:original.publication,
  transition_ns:original.transition_ns,closed:original.closed,
  quote_attempts:original.counts.quote_attempts,offer_submit_attempts:original.counts.offer_submit_attempts,
  reading_submit_attempts:original.counts.reading_submit_attempts,observer_errors:original.counts.observer_errors};
 const emitted=refused?JSON.stringify(refusal):raw;
 return {raw,identity,original_compact:H.identity(JSON.stringify(original)),all_old_values_preserved:true,
  added_bytes:identity.size_bytes-H.utf8(JSON.stringify(original)).length,
  lines,refused,emitted,emitted_identity:H.identity(emitted),
  parent_pretty_bytes:H.utf8(JSON.stringify({journey_charter_availability_observation:JSON.parse(emitted)},null,2)).length,
  maximum_count:65535,first_latest_rows:2,scope:"Static serialization widths only, not invented native observations or Java/Gson execution. Compact gate unchanged; later parent pretty printing is outside this gate."};
}

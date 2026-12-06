function verifyCA2JourneySavedParts(manifestText,custodyText,partTexts,G,utf8Utility){
"use strict";
const checks=[];function check(label,value){checks.push({label,pass:!!value});if(!value)throw Error(label);}
const expected={size_bytes:4057832,sha256:"ad3c219abdde2a227062451ee4140180e5de074c958a8fb01f197ebd8ae8d19f",git_blob:"a8bb23695b3ed5bc366a2c606b631b62a632f409"};
check("manifest exact saved object",G.blob(manifestText)==="7de3301f2629a930fdcd7a0d1bc26b888ef4b9f6");
check("custody exact saved object",G.blob(custodyText)==="4abe20f93061100a431bc2d4041e0475f6669a12");
const manifest=JSON.parse(manifestText),custody=JSON.parse(custodyText);
check("manifest full original identity",JSON.stringify(manifest.original)===JSON.stringify(expected));
check("custody full original identity",JSON.stringify(custody.original)===JSON.stringify(expected));
check("manifest count17",manifest.chunk_count===17&&manifest.chunks.length===17&&partTexts.length===17);
check("original owner remains Client",custody.owner==="/root/merge_client_acceptance"&&custody.lane==="journey"&&custody.run_id===47613277149&&custody.job_id===145967599163);
check("actual source remains CA2",custody.source==="e210d901071405b682af9888d9efe6c5acc4f430"&&custody.registration.git_blob==="166fed148dcd827d02cc6ae6403e95e3920bdb09"&&custody.source_binding.git_blob==="43a4d7c7b9e0c3bf524fe3b318c5362b8ada4e7d");
check("original custody spent once unchanged",custody.original_endpoint_requests===1&&custody.retry===false&&custody.untouched_connector_text===true);
check("source preservation contract exact",manifest.strict_utf8_without_replacement===true&&manifest.no_normalization_or_truncation===true&&manifest.original_has_BOM===true&&custody.BOM_preserved===true);
check("original whole GET excluded",manifest.direct_whole_readback_attempted===false&&manifest.direct_whole_readback_exact===false&&custody.direct_whole_readback_exact===false);
let chars=0,bytes=0;const records=[],byteParts=[];
for(let i=0;i<partTexts.length;i++){
 const row=manifest.chunks[i],text=partTexts[i];
 check("part"+i+" exact index",row.index===i);
 check("part"+i+" complete string",typeof text==="string");
 check("part"+i+" contiguous char range",row.char_start===chars&&row.char_end_exclusive-row.char_start===text.length);
 check("part"+i+" bounded UTF16 chunk",text.length>0&&text.length<=250000);
 check("part"+i+" contiguous byte range",row.byte_start===bytes&&row.byte_end_exclusive-row.byte_start===row.size_bytes);
 const encoded=utf8Utility.encodeUtf8Strict(text);
 check("part"+i+" strict UTF8 roundtrip",utf8Utility.decodeUtf8Strict(encoded,row.size_bytes)===text);
 const id=G.identity(text);
 check("part"+i+" byte size",id.size_bytes===row.size_bytes&&encoded.length===row.size_bytes);
 check("part"+i+" SHA256",id.sha256===row.sha256);
 check("part"+i+" Git blob",id.git_blob===row.git_blob);
 check("part"+i+" preserved complete original part",row.full_readback===true);
 if(i>0)check("part"+i+" no split surrogate boundary",!(partTexts[i-1].charCodeAt(partTexts[i-1].length-1)>=0xD800&&partTexts[i-1].charCodeAt(partTexts[i-1].length-1)<=0xDBFF)&&!(text.charCodeAt(0)>=0xDC00&&text.charCodeAt(0)<=0xDFFF));
 byteParts.push(encoded);chars+=text.length;bytes+=encoded.length;
 records.push({index:i,char_start:row.char_start,char_end_exclusive:row.char_end_exclusive,byte_start:row.byte_start,byte_end_exclusive:row.byte_end_exclusive,identity:id,strict_utf8_roundtrip:true,complete_saved_chunk_verified:true});
}
check("all UTF16 units accounted",chars===4057698&&chars===manifest.chunks.at(-1).char_end_exclusive);
check("all original bytes accounted",bytes===expected.size_bytes&&bytes===manifest.chunks.at(-1).byte_end_exclusive);
const joined=partTexts.join(""),allBytes=new Uint8Array(bytes);let at=0;for(const b of byteParts){allBytes.set(b,at);at+=b.length;}
check("ordered byte concatenation complete",at===bytes);
check("ordered text concatenation complete",joined.length===chars);
check("complete strict decode preserves exact text",utf8Utility.decodeUtf8Strict(allBytes,expected.size_bytes)===joined);
const whole=G.identity(joined),byteIdentity=utf8Utility.identityBytes(allBytes);
check("complete joined UTF8 identity",JSON.stringify(whole)===JSON.stringify(expected));
check("complete byte vector identity",byteIdentity.bytes===expected.size_bytes&&byteIdentity.sha256===expected.sha256&&byteIdentity.git_blob===expected.git_blob);
check("original BOM retained as UTF16 unit",joined.charCodeAt(0)===0xFEFF);
check("original BOM retained as UTF8 bytes",allBytes[0]===0xEF&&allBytes[1]===0xBB&&allBytes[2]===0xBF);
const encodedWhole=utf8Utility.encodeUtf8Strict(joined);
check("complete reencode byte-for-byte",encodedWhole.length===allBytes.length&&encodedWhole.every((value,index)=>value===allBytes[index]));
check("no chunk data lost at joins",records.every((row,i)=>joined.slice(row.char_start,row.char_end_exclusive)===partTexts[i]));
return {schema:1,status:"COMPLETE_CA2_JOURNEY_ORIGINAL_RECONSTRUCTED_FROM_SAVED_PARTS",original:whole,manifest:G.identity(manifestText),custody:G.identity(custodyText),parts:records,chunk_count:17,total_utf16_units:chars,total_bytes:bytes,original_has_BOM:true,strict_utf8_without_replacement:true,no_normalization_or_truncation:true,complete_ordered_parts_identity_exact:true,direct_whole_original_gets:0,original_endpoint_requests_by_this_task:0,archive_requests_by_this_task:0,git_tree_or_ref_actions:0,original_owner_authority_changed:false,whole_blob_pointer_basis:"Complete original identity independently reconstructed from all17 exact saved chunks; no direct whole-blob GET or current whole-object availability claim.",helper_contract:{hash_helper:"28038afa3843be48e4a18ebed257a9790242d5a4",strict_utf8_utility:"7852e040beff662ebf95dbcabb83d4003375c934",used_methods:["encodeUtf8Strict","decodeUtf8Strict","identityBytes"],log_or_report_parser_methods_invoked:false},check_count:checks.length,checks};
}

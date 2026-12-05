(function verifyOriginalJourneyChunks(chunks,manifest,H){
"use strict";
if(!Array.isArray(chunks)||chunks.length!==40||manifest.chunk_count!==40)throw Error("exact forty chunks required");
let charAt=0,byteAt=0;
for(let i=0;i<chunks.length;i++){
 const c=chunks[i],m=manifest.chunks[i];
 if(typeof c!=="string"||m.index!==i||m.start_utf16!==charAt||m.start_utf8_byte!==byteAt||!m.full_saved_readback_exact)throw Error("ordered chunk metadata");
 const id=H.identity(c);
 if(JSON.stringify(id)!==JSON.stringify(m.identity)||c.length>131072||id.size_bytes>393216)throw Error("complete chunk identity");
 charAt+=c.length;byteAt+=id.size_bytes;
 if(m.end_utf16!==charAt||m.end_utf8_byte!==byteAt)throw Error("chunk end");
}
const original=chunks.join(""),identity=H.identity(original);
if(identity.git_blob!=="3d247c54022142eb176142462fa9a66d558c1e1a"||identity.sha256!=="c4c0640cf7272ff002f3a1027ba1f6991e02376106b197322a4fc47e9e82db8f"||identity.size_bytes!==5163158)throw Error("whole original identity");
if(JSON.stringify(identity)!==JSON.stringify(manifest.whole)||byteAt!==identity.size_bytes||original.charCodeAt(0)!==0xFEFF)throw Error("original/BOM reconstruction");
return {schema:1,kind:"exact_original_journey_chunk_reconstruction_proof",whole:identity,complete_chunks_verified:chunks.length,full_saved_chunk_readback_claims:manifest.chunks.every(x=>x.full_saved_readback_exact),whole_original_leading_bom:true,original_endpoint_requests:1,whole_git_blob_created:true,whole_direct_saved_blob_readback_verified:false,whole_saved_readback_via_exact_chunks:true,all_original_returned_code_units_reconstructed:charAt,all_original_utf8_bytes_reconstructed:byteAt,content_interpretation:false};
})

/* Exact static source checker. Inputs must be immutable fetched UTF-8 texts. No I/O or decoder/log execution. */
(function checkIoDecoder(oldText,newText,derivation,spec,H){
"use strict";
function need(v,m){if(!v)throw Error(m);}
function identity(s){return H.identity(s);}
need(identity(oldText).git_blob==="04a830b0a1da09eb16f9fc42c32f6b54882b9102","baseline");
need(identity(newText).git_blob==="56609fff6b72ed70a388f75585a99b8aa9c52c73","candidate");
function apply(text,reverse){let pos=0,out="";for(const q of derivation.spans){const at=reverse?q.candidate_offset:q.base_offset,a=reverse?q.after:q.before,b=reverse?q.before:q.after;need(Number.isSafeInteger(at)&&at>=pos&&text.slice(at,at+a.length)===a,"span");out+=text.slice(pos,at)+b;pos=at+a.length;}return out+text.slice(pos);}
need(apply(oldText,false)===newText&&apply(newText,true)===oldText,"whole_reconstruction");
function def(s,n){const p=s.indexOf("function "+n+"(");need(p>=0,n);const e=s.indexOf("\nfunction ",p+1);return s.slice(p,e<0?s.length:e).trimEnd();}
const shared=["obj","same","keys","integer","digest","triplet","parseJson"];
for(const n of shared)need(def(oldText,n)===def(newText,n),"shared_"+n);
function loop(s){const p=s.indexOf("  for(let i=0;i<lines.length;i++){"),e=s.indexOf("  need(!current&&completion",p);need(p>=0&&e>p,"loop");return s.slice(p,e);}
const normalized=loop(newText).replaceAll("HG_PHASE6_IO_SOURCE_","HG_PHASE6_NATIVE_CLASS_").replace("bindHeader(h,index,binding);","bindHeader(h,index);").replace("q.helper_commit===binding.helper_commit","q.helper_commit===HELPER");
need(normalized===loop(oldText),"whole_framing");
const match=newText.match(/^const PENDING_SPEC = (.+);$/m);need(match&&JSON.stringify(JSON.parse(match[1]))===JSON.stringify(spec),"fixed_spec");
new Function("return "+newText);
return {exact_forward_reverse:true,indexed_spans:derivation.spans.length,shared_complete_functions:shared,framing_preserved:true,spec_equal:true,syntax_only:true,no_log_or_native_execution:true};
})

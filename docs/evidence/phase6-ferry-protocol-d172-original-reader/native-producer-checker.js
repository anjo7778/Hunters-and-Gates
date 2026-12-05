(function checkD172Derivation(inputs,derivation,H){
"use strict";function need(v,m){if(!v)throw Error(m);}
const counts={};
for(const name of ["producer","workflow"]){
 const base=inputs["base_"+name],out=inputs[name],part=derivation[name];
 need(H.identity(base).git_blob===part.base.git_blob&&H.identity(out).git_blob===part.output.git_blob,"identity_"+name);
 let current=base;
 for(const e of part.edits){const at=e.offset_utf16;need(Number.isSafeInteger(at)&&at>=0&&current.slice(at,at+e.old.length)===e.old,"forward_"+name);current=current.slice(0,at)+e.new+current.slice(at+e.old.length);}
 need(current===out,"forward_complete_"+name);
 for(const e of part.edits.slice().reverse()){const at=e.offset_utf16;need(current.slice(at,at+e.new.length)===e.new,"reverse_"+name);current=current.slice(0,at)+e.old+current.slice(at+e.new.length);}
 need(current===base,"reverse_complete_"+name);counts[name]=part.edits.length;
}
const old=JSON.parse(inputs.base_spec),neu=JSON.parse(inputs.spec),forward=JSON.parse(inputs.base_spec),reverse=JSON.parse(inputs.spec);
need(H.identity(inputs.base_spec).git_blob===derivation.spec.base.git_blob&&H.identity(inputs.spec).git_blob===derivation.spec.output.git_blob,"spec_id");
for(const e of derivation.spec.field_changes){need(JSON.stringify(forward[e.key])===JSON.stringify(e.old)&&JSON.stringify(reverse[e.key])===JSON.stringify(e.new),"spec_field");forward[e.key]=e.new;reverse[e.key]=e.old;}
need(JSON.stringify(forward)===JSON.stringify(neu)&&JSON.stringify(reverse)===JSON.stringify(old),"spec_objects");
const format=(v,like)=>JSON.stringify(v,null,like.includes("\n  ")?2:undefined)+(like.endsWith("\n")?"\n":"");
need(format(forward,inputs.spec)===inputs.spec&&format(reverse,inputs.base_spec)===inputs.base_spec,"spec_complete_bytes");
counts.spec_fields=derivation.spec.field_changes.length;
return {exact_full_forward_reverse:true,...counts,no_execution:true};
})

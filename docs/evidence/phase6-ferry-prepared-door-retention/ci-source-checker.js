function auditPreparedFerrySource(base,candidate,patchText,derivedText,mapText,G){
 const checks=[];const need=(name,pass)=>{checks.push({name,pass:!!pass});if(!pass)throw Error(name);};
 const ids={base:G.identity(base),candidate:G.identity(candidate),patch:G.identity(patchText),derivation:G.identity(derivedText),source_map:G.identity(mapText)};
 need("exact_full_base",ids.base.git_blob==="80ffc0f45a90187ec178e5febd05187f184dc074");
 need("exact_full_candidate",ids.candidate.git_blob==="06401be5cef3dd683d76f5e42554ac73b7f3319e"&&ids.candidate.size_bytes===143617);
 const d=JSON.parse(derivedText),m=JSON.parse(mapText);
 need("five_indexed_edits",d.edits.length===5);let f=base;
 for(const [i,e]of d.edits.entries()){need("forward_span_"+i,f.slice(e.index,e.index+e.before.length)===e.before);f=f.slice(0,e.index)+e.after+f.slice(e.index+e.before.length);}
 need("entire_forward_candidate",f===candidate);
 for(let i=d.edits.length-1;i>=0;i--){const e=d.edits[i];need("reverse_span_"+i,f.slice(e.index,e.index+e.after.length)===e.after);f=f.slice(0,e.index)+e.before+f.slice(e.index+e.after.length);}
 need("entire_reverse_base",f===base);
 function apply(text,reverse){const lines=text.split("\n");if(lines.at(-1)==="")lines.pop();const pl=patchText.split("\n"),out=[];let at=0,hunks=0;
 for(let i=0;i<pl.length;i++){const h=pl[i].match(/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@/);if(!h)continue;hunks++;let remove=[],add=[];const start=Number(h[reverse?3:1])-1;
  for(i++;i<pl.length&&!pl[i].startsWith("@@");i++){const x=pl[i];if(!x&&i===pl.length-1)break;if(x[0]===" "){remove.push(x.slice(1));add.push(x.slice(1));}else if(x[0]==="-"){(reverse?add:remove).push(x.slice(1));}else if(x[0]==="+"){(reverse?remove:add).push(x.slice(1));}else throw Error("patch_line");}
  i--;need("patch_"+reverse+"_"+hunks+"_count",remove.length===Number(h[reverse?4:2])&&add.length===Number(h[reverse?2:4]));
  need("patch_"+reverse+"_"+hunks+"_context",start>=at&&JSON.stringify(lines.slice(start,start+remove.length))===JSON.stringify(remove));out.push(...lines.slice(at,start),...add);at=start+remove.length;
 }
 need("five_unified_hunks_"+reverse,hunks===5);out.push(...lines.slice(at));return out.join("\n")+"\n";}
 need("full_unified_forward",apply(base,false)===candidate);need("full_unified_reverse",apply(candidate,true)===base);
 function region(t,start,end){let i=t.indexOf(start);if(i<0)throw Error(start);let j=end?t.indexOf(end,i+start.length):t.length;if(j<0)throw Error(end);return t.slice(i,j);}
 function method(t,name){const lines=t.split("\n"),i=lines.findIndex(x=>/^    (?:private |public |static )/.test(x)&&x.includes(" "+name+"("));if(i<0)throw Error(name);let j=i+1;while(j<lines.length&&lines[j]!=="    }")j++;if(j===lines.length)throw Error(name);return lines.slice(i,j+1).join("\n");}
 const protectedNames=["ferryContextMatches","resetFerryPreparation","resetFerryPath","ferrySupportMatches","observePreparedFerryClosure","releaseFerryEntry","guideFerryPreparation","recordFerryPreparation","sameRailDoor","atAirDoorPad","guideAirApproach","nativeWait","continueRailRiderInput"];
 const methods=[];for(const n of protectedNames){const x=method(base,n),y=method(candidate,n);need("protected_method_"+n,x===y);methods.push({name:n,identity:G.identity(x)});}
 const suffix=region(base,"    private void observePreparedFerryClosure(",null);
 need("whole_remaining_closure_rail_air_wait_suffix_exact",suffix===region(candidate,"    private void observePreparedFerryClosure(",null));
 const fleet=region(base,"        for(VehicleExtension vehicle:MinecraftClientData.getInstance().vehicles){","        Door selected=doors.stream()");
 need("whole_original_eligible_fleet_exact",fleet===region(candidate,"        for(VehicleExtension vehicle:MinecraftClientData.getInstance().vehicles){","        Door selected=doors.stream()"));
 need("original_wait_and_local_attachment_precede_recenter",candidate.indexOf("if(bounded&&!nativeWait(ride,leg))return false;")<candidate.indexOf("boolean recenteringFerry=")&&candidate.indexOf('"native_local_attachment_observed"')<candidate.indexOf("boolean recenteringFerry="));
 need("recenter_returns_only_after_fleet_and_diagnostics",candidate.indexOf("if(recenteringFerry)return false;")>candidate.indexOf('LOG.info("Native passenger timetable diagnostic'));
 need("no_new_world_native_mutators_in_edits",d.edits.every(e=>!/\b(?:teleportTo|setPos|setDeltaMovement|startRiding|setTarget|setGameTime|setDayTime|setForced)\s*\(/.test(e.after)));
 need("only_current_eligible_door_is_selected",d.edits[2].after.includes("selected=doors.stream().filter(door->sameRailDoor(prepared.door,door))")&&d.edits[2].after.includes("prepared.support!=null&&!prepared.released"));
 need("recenter_invalidates_prior_hold_and_closure",d.edits[4].after.includes("prepared.held=false;prepared.closed=false;"));
 need("new_source_map_single_exact_file",m.base_commit==="b0c9d0e12c1b2c04067f71e6339641b45fa64a17"&&m.elements.length===1&&m.elements[0].sha===ids.candidate.git_blob&&m.elements[0].base_blob===ids.base.git_blob&&m.production_changes===0);
 return {schema:1,kind:"independent_ferry_prepared_door_source_preservation_proof",inputs:ids,checks,protected_methods:methods,protected_suffix_identity:G.identity(suffix),eligible_fleet_identity:G.identity(fleet),scope:"Pure V8 exact text and source-bound static checks only. No Java compilation, native execution, accepted-log simulation, refs or original requests; runtime efficacy remains pending."};
}

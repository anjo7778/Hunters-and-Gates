(function(inputs,G){
"use strict";
const checks=[];
function ok(name,v,detail){if(!v)throw new Error("PINNED_SELECTOR_STATIC_CHECK_FAILED "+name);checks.push({name,pass:true,...(detail===undefined?{}:{detail})});}
const primary=JSON.parse(inputs.primary),literal=JSON.parse(inputs.literal);
const pins={"MemberInfo":{"size_bytes":36021,"sha256":"c0ffd0c0dcf11e608a6700e33b516c9ef9e9d88699a370b83ecc545094b35b34","git_blob":"70545d4c0d6dacbab3f68b9662afbb5ecc6f04b7"},"TargetSelectors":{"size_bytes":15117,"sha256":"3f036c974bb2a1c5c4ea0596fdb0be1e60c77afbb27632ff41cbdbc0720b1cee","git_blob":"b46ee143ecd4ea6efbb24b6277fdda2465652b96"},"InjectionInfo":{"size_bytes":29167,"sha256":"c951ae70f38685444f873028986eebbf603401c36eb80e4263650c95c6d559d0","git_blob":"743ca0dff43641567d0f189f84c6cd9db753cfc1"},"Local":{"size_bytes":2429,"sha256":"bb4c0c048a4bb13d9f6de4a8335d11a13c464d27168fbc8da59710f6e5469937","git_blob":"05259f5b5ac333656a5a51ec1ee0e8da101d238a"},"WrapOperation":{"size_bytes":5529,"sha256":"5320e195d9774277243ece0db8c548dd88dbf7228f5eff917740a2975ea99c63","git_blob":"41d2facade3de27cfda7ab314370cdd4f0805084"},"TargetSelector":{"size_bytes":22347,"sha256":"bf9a2c1e0dedf2ac71025946155d60553d361b893543abf44a2d127b480f25b1","git_blob":"2d7e61ce2fef3ac673da476fd0a6df28a9b8e570"},"MemberMatcher":{"size_bytes":9514,"sha256":"f75d674741b9a646966712c08c7c7e3990a8ffafcac3324b40bb8fbfa3c93312","git_blob":"2ab8dd4fa2f0c3c5735fa3b1dc0fd75e0f3107fc"},"WrapOperationInjectionInfo":{"size_bytes":3988,"sha256":"72b1d11f2360b02036705ed802a35d3ef373bc64c0f617d914dff2b0498fbc9c","git_blob":"a7bf721bf27e051d91c28ecdc50c8d8fcb072867"},"LocalSugarApplicator":{"size_bytes":6540,"sha256":"a7647a531b5226356ce33c82ef14e08646c9d8939cd5eacd49ceb1c5ca90bc28","git_blob":"5483fd34c1fb30b08cd66bfe900f4e3a0515cc2f"},"LocalVariableDiscriminator":{"size_bytes":15040,"sha256":"929abcfe05e9af583c95a08ae3d545ac243868ea2ab20f27b9e579ca26564bdc","git_blob":"676665b311a000d888b312f7aac543dbf75da3f8"},"MixinExtrasLateInjectionInfo":{"size_bytes":2165,"sha256":"f46bf1b0c2fc666c3b502f88c7f40cca0a774fe2f1f6eeecae072b997880357a","git_blob":"d8e3d89c1cf41fe01130897f26d994fd5c7eaa72"},"MixinExtrasInjectionInfo":{"size_bytes":785,"sha256":"bc3cc387c2e3feb697f956a060e7de2d64f7866bf79600ae6b4d329d311e4993","git_blob":"77bbe53364a95523a34d51023c3467df71e3083e"},"WrapOperationInjector":{"size_bytes":23201,"sha256":"0d14e7e748e79117d0273044487a8ea19eba8f680845ade172e4c12ce3c89b79","git_blob":"314c6a9c621aba0367dec7466591e710dd693e40"},"Injector":{"size_bytes":31878,"sha256":"10da667a56560546010cb062d26c8041412b6ed93f4845681ec2da30b0413562","git_blob":"a9d2236f02f2c707c8ec9d9c39102d5bda31816e"},"LateInjectionApplicatorExtension":{"size_bytes":2345,"sha256":"a3dbef5acddd449c26c6dcba16a047e6e8fb1e50b50a43c86a99dcb754ec1091","git_blob":"7f1b0faff65388b265a5440c5556789bf72e2e7e"}};
const by={};
for(const s of primary.sources){ok(s.name+" unique",!by[s.name]);by[s.name]=s.content;ok(s.name+" exact identity",JSON.stringify(G.identity(s.content))===JSON.stringify(pins[s.name]));ok(s.name+" commit-pinned URL",s.url.includes("ref="+(s.url.includes("/FabricMC/")?"5c563d94c8612b8cdaa876dc6c7b47d51cd59b97":"b78912113b5b037dfd27d4b651231fd6895243bb")));}
ok("15 complete primary source bodies",Object.keys(by).length===15);
ok("actual saved runtime log identity",G.identity(inputs.journey_log).git_blob==="865326ece447969faee1ac0250bf1d2be59363a2");
ok("actual saved ServerLevel identity",G.identity(inputs.ServerLevel).git_blob==="8ea26a88f5885242ee58dd0bfa5c877827b977b0");
by.journey_log=inputs.journey_log;by.ServerLevel=inputs.ServerLevel;
for(const t of primary.tags){ok("tag raw identity "+t.url,JSON.stringify(G.identity(t.raw_content))===JSON.stringify(t.raw_identity));ok("tag parse equality "+t.url,JSON.stringify(JSON.parse(t.raw_content))===JSON.stringify(t.parsed));}
ok("exact Fabric release tag",primary.tags[0].parsed.some(x=>x.ref==="refs/tags/0.16.4+mixin.0.8.7"&&x.object.sha==="5c563d94c8612b8cdaa876dc6c7b47d51cd59b97"&&x.object.type==="commit"));
ok("exact MixinExtras release tag",primary.tags[1].parsed.some(x=>x.ref==="refs/tags/0.5.5"&&x.object.sha==="b78912113b5b037dfd27d4b651231fd6895243bb"&&x.object.type==="commit"));
for(const s of literal.selections){const c=by[s.name],ls=c.split("\n");const text=ls.slice(s.line_start-1,s.line_end).join("\n");const start=G.utf8(ls.slice(0,s.line_start-1).join("\n")+(s.line_start>1?"\n":"")).length;ok(s.name+" full source "+s.line_start,JSON.stringify(G.identity(c))===JSON.stringify(s.source_identity));ok(s.name+" literal "+s.line_start,text===s.text);ok(s.name+" byte bounds "+s.line_start,start===s.utf8_byte_start&&start+G.utf8(text).length===s.utf8_byte_end_exclusive);ok(s.name+" selection hash "+s.line_start,JSON.stringify(G.identity(text))===JSON.stringify(s.selection_identity));}
function has(n,label,t){ok(n+" "+label,by[n].includes(t));}
has("journey_log","actual Mixin0.8.7", "SpongePowered MIXIN Subsystem Version=0.8.7");
has("journey_log","actual Fabric0.16.4", "/0.16.4+mixin.0.8.7/");
has("journey_log","actual Extras0.5.5","MixinExtrasServiceImpl(version=0.5.5)");
has("TargetSelector","trailing slash pattern dispatch",'if (string.endsWith("/"))');
has("TargetSelector","MemberMatcher route","MemberMatcher regexMatcher = MemberMatcher.parse(string, context);");
has("MemberMatcher","descriptor source","SOURCE_DESC = 2");
has("MemberMatcher","unlimited method candidates","return Integer.MAX_VALUE;");
has("MemberMatcher","zero minimum candidates","return 0;");
has("MemberMatcher","Java regex find","this.patterns[i].matcher(args[i]).find()");
has("MemberMatcher","explicit non-remappable limit","This selector is not remappable");
has("MemberMatcher","compile original regex","Pattern.compile(matcher.group(3))");
has("TargetSelectors","scan all methods","for (MethodNode target : this.targetClassNode.methods)");
has("TargetSelectors","static handler includes both targets","(this.isStatic || !Bytecode.isStatic(target))");
has("TargetSelectors","nested traversal disabled","// this.findNestedTargets();");
has("MemberInfo","default becomes single","return new MemberInfo(this.name, this.owner, this.desc, Quantifier.SINGLE, this.tail);");
has("WrapOperation","method string array","String[] method();");
ok("WrapOperation no Desc target member",!by.WrapOperation.includes("Desc[] target"));
has("WrapOperationInjectionInfo","late InjectionInfo inheritance","extends MixinExtrasLateInjectionInfo");
has("WrapOperationInjectionInfo","prepare inherited","super.prepare();");
has("MixinExtrasInjectionInfo","InjectionInfo inheritance","extends InjectionInfo");
has("InjectionInfo","parse selector","TargetSelector.parse(Annotations.<String>getValue(this.annotation, \"method\", false), this, selectors);");
has("InjectionInfo","allow bounded by required","this.maxCallbackCount = Math.max(Math.max(this.requiredCallbackCount, 1), allow);");
has("InjectionInfo","minimum count refusal","this.injectedCallbackCount < this.requiredCallbackCount");
has("InjectionInfo","maximum count refusal","this.injectedCallbackCount > this.maxCallbackCount");
has("MixinExtrasLateInjectionInfo","count all selected nodes","callbackTotal += nodes.size();");
has("MixinExtrasLateInjectionInfo","late minimum/maximum check","public void latePostInject() {\n        super.postInject();");
has("LateInjectionApplicatorExtension","queue count check","new Runnable[]{injectorInfo::lateInject, injectorInfo::latePostInject}");
has("LateInjectionApplicatorExtension","execute queued postcheck","injection[1].run();");
has("WrapOperationInjector","nonexact staticness","this.checkTargetModifiers(target, false);");
has("Injector","only instance to static rejected","!exactMatch && !this.isStatic && target.isStatic");
has("Local","args-only annotation","boolean argsOnly() default false;");
has("LocalSugarApplicator","uses args-only","isArgsOnly = Annotations.getValue(sugar, \"argsOnly\", (Boolean) false);");
has("LocalSugarApplicator","plain local load","new VarInsnNode(targetLocalType.getOpcode(Opcodes.ILOAD), index)");
has("LocalVariableDiscriminator","args-only from parameters","Type argType = target.arguments[arg++];");
has("LocalVariableDiscriminator","exact type equality","!local.type.equals(context.returnType)");
has("LocalVariableDiscriminator","only exactly one","if (count == 1)");
has("LocalVariableDiscriminator","zero/multiple refuse","throw new InvalidImplicitDiscriminatorException(\"Found \" + count + \" candidate variables but exactly 1 is required.\");");
ok("two source eligibility callsites",by.ServerLevel.split(".inEntityTickingRange(").length-1===2);
has("ServerLevel","Consumer lambda source","this.entityTickList.forEach(p_308566_ -> {");
has("ServerLevel","exact lambda Entity eligibility","inEntityTickingRange(p_308566_.chunkPosition().toLong())");
has("ServerLevel","other Boolean BlockPos method","public boolean isPositionEntityTicking(BlockPos");
has("ServerLevel","declared ProfilerFiller capture","ProfilerFiller profilerfiller = this.getProfiler();");
has("ServerLevel","declared TickRateManager capture","TickRateManager tickratemanager = this.tickRateManager();");
has("ServerLevel","exact TickRateManager import","import net.minecraft.world.TickRateManager;");
has("ServerLevel","exact ProfilerFiller import","import net.minecraft.util.profiling.ProfilerFiller;");
has("ServerLevel","two Entity argument exclusion","private void tickPassenger(Entity p_8663_, Entity p_8664_)");
const loop=by.ServerLevel.split("\n").slice(399,426).join("\n");
ok("three isRemoved source sites inside Consumer",loop.split(".isRemoved()").length-1===3);
ok("one range source site inside Consumer",loop.split(".inEntityTickingRange(").length-1===1);
ok("one freeze source site inside Consumer",loop.split(".isEntityFrozen(").length-1===1);
ok("one discard source site inside Consumer",loop.split(".shouldDiscardEntity(").length-1===1);
return {kind:"phase6-journey-selector-static-proof-v1",result:"CLEAR_WITH_NAMED_RUNTIME_AND_APPLICATION_LIMITS",checks,check_count:checks.length,input_identities:{primary:G.identity(inputs.primary),literal:G.identity(inputs.literal),journey_log:G.identity(inputs.journey_log),ServerLevel:G.identity(inputs.ServerLevel)},not_executed:["Java compiler/JVM","Mixin or MixinExtras factory/selector application","Minecraft/native","original Actions log or artifact requests"]};
})

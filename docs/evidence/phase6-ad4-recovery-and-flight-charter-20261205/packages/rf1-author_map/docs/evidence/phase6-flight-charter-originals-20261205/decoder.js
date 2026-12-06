/* Pure V8 pending fc1 push Journey whole-report, retained-watchdog and opaque optional movement/vehicle-section transport decoder. No I/O or native execution.
 * Dependency: exact reviewed utility blob 7852e040beff662ebf95dbcabb83d4003375c934.
 * Verify that source with Git helper28038, eval it, then pass the returned U here.
 * Only U strict byte/base64/UTF-8/JSON/hash methods are used; its old rail parser is NOT called.
 * Pass decodeGzipBounded from exact reviewed wrapper f4d735e47f3e25dec637b6d16be7045d6c1aac3a
 * with its pinned pako source. No gzip implementation or bound is changed here.
 */
(function createJourneyMovementReportDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,reportBytes:16*1024*1024,pngBytes:2*1024*1024,memberBytes:16*1024*1024,members:512,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"9038074f33fff741ebacb11b3d75c119d7d33cff","source_tree":"f43c0dc9216c4a9677723c0f0363bc61a27842ed","event_head":"9038074f33fff741ebacb11b3d75c119d7d33cff","source_parent":"ad4e80d58376cf4ca5306a96729d7fa7132cdb66","source_role":"push_head","source_event":"push","source_branch":"diagnostic/phase6-flight-charter-observations-20261205","source_workflow":".github/workflows/phase6-flight-charter-observations.yml","run_id":47577552331,"run_attempt":1,"run_terminal_required":true,"run_conclusion":null,"job_id":145854239599,"job_name":"rendered-journeys","job_conclusion":null,"artifact_id":null,"artifact_name":null,"artifact_bytes":null,"artifact_sha256":null,"expected_seed":24,"expected_country_size":1024,"helper_branch":"diagnostic/phase6-flight-charter-originals-20261205","helper_parent":"9038074f33fff741ebacb11b3d75c119d7d33cff","original_full_job_log":null,"terminal_metadata_blob":null,"artifact_metadata_blob":null};
const CANONICAL={"addon/src/clientTest/java/com/huntersandgates/test/client/JourneyMovementChunkObservation.java":{"bytes":33933,"sha256":"f2d3e12710799e27dec7443690b588652f9765c0064fa78db19b9c7de333e6ef","git_blob":"78508af7bbdd063e65d55f117c8c87765bef8a77"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementPacketMixin.java":{"bytes":1397,"sha256":"20bd24953e0ac3745025b9b22c79ba4e43434debb2f9ad93c710c95fb5cd565c","git_blob":"8921f0c7e015d27d747836f179f98815dfe116da"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementEntityMixin.java":{"bytes":1336,"sha256":"0bdd8d52621845fe80384fdc5ef711038c2f7c42d16540d7f598d0fd0d5f53ca","git_blob":"9c718fc6d39fbd24c9424425a83d78b4e0d5ba69"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementLevelMixin.java":{"bytes":1504,"sha256":"fe40921ceb01395500749ba884a6ccde44f7d1473b62e29168be1d7e9feef399","git_blob":"65f30a16bcf6f5fcc80e9c9680e3777954dee294"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementChunkCacheMixin.java":{"bytes":6532,"sha256":"294c84dba2ecc8320fcc1bb803f70dc6274b8e349eb0415abab8fadc4ef0bea6","git_blob":"7425d6680dfe6ec7cf2cdb7e1f3507b6bddb44cb"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementMixinPlugin.java":{"bytes":1379,"sha256":"889740246c4a439229769434dfbb5b235c492f27f959ad4396c5cafd05bbadae","git_blob":"d5b1f091577e4aabc40fbaf5f23a3ca89350d659"},"addon/src/clientTest/resources/huntersgates.client_test.journey_movement_observation.mixins.json":{"bytes":522,"sha256":"5d82e13af9c62434734c78783720e21e05af722e46c0a8e5a2839cf2efd335b8","git_blob":"8c8f220af1f898e49f019323e84520fa8dc1c65e"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java":{"bytes":58243,"sha256":"3dd2600c36f23ade775d3c489cd9d35c8e99d1299e1be0c261c991621e1f5a70","git_blob":"6d5b5b06f58ade59914fe70a767f36197294a423"},"addon/src/clientTest/resources/META-INF/neoforge.mods.toml":{"bytes":976,"sha256":"8d9a6a2f5253dfdde32862953b494b1c95ff8732e2a70cd4b3039b40c7d218b4","git_blob":"f314147760e6c2dace66646de329a5962b8b41d1"},".github/workflows/modern-world.yml":{"bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},"tools/verify_modern_journeys.py":{"bytes":42972,"sha256":"59b0895b51af001d993a3b394a23487775798a43211e72838571a4b7bdf92840","git_blob":"1f477cf9b994b527462edb7785f4c31883420d8d"},"tools/verify_modern_smoke.py":{"bytes":15951,"sha256":"5e12129544e918e7f4f662e83b0d627309962f9ae530c4aafddded8491b47a04","git_blob":"ae496a0200738c546a8c8483b4f865632c81ba1b"},"tools/verify_client_smoke.py":{"bytes":154563,"sha256":"7b328680118caac573113de6127cfd2e3960e548da0ee61b1142f417548e32f3","git_blob":"bed659d55236c1bc7afaf86a434a92ac7ca7a156"},"addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java":{"bytes":29598,"sha256":"40e378106efd7d273740468c029cd22560e7fc573268c646b0f16a609f6f88a3","git_blob":"51b81ffbce4cef0592883dd8b83452911d64b19b"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernRoadJourneys.java":{"bytes":57359,"sha256":"58d00508c534c35c696bac965376e526b5770cbfc8f165f36ae80f58708cc566","git_blob":"9522db4133bb700a66edba92a4c1aa8e70c7b3f4"},"addon/src/main/java/com/huntersandgates/transport/vehicle/RoadTrafficServer.java":{"bytes":70719,"sha256":"fafd4d13fe8647de2ff883b789376f67e52cb91fe0c0f0e4c0065d1d3c89ec41","git_blob":"33be2c873a69e71acb3f0742ea6096b9e16545f8"},"addon/src/clientTest/java/com/huntersandgates/test/client/JourneyVehicleTickingObservation.java":{"bytes":24402,"sha256":"5c366d046e6a6ca2fdf87a95ed1fd4748dd52f969601574191397f9a64cead6c","git_blob":"949faf4d027e983e7953ed5072405f9d0c8f87d4"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyVehicleTickMixin.java":{"bytes":6094,"sha256":"1628e1ee19a3066658d6db95cb121512b9a7c2c117b4723af3294992cbdf1d44","git_blob":"0467fbbc1320e8741163a9eba3f68f0bad69aa84"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyVehicleLifecycleMixin.java":{"bytes":1725,"sha256":"c7cca8ab441ccfa775deb08d95e087a7e345ed7cbe3ee19ae8c4c997dd91237a","git_blob":"db62b4a2760f7733440885617efed90b10d65ea3"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyVehicleRoadLookupMixin.java":{"bytes":1577,"sha256":"6626fff402292d144254d1d65ccf53b41180bf784a021d3e06096c2fd99e72f2","git_blob":"7ab644243ccd4fd865a0d1a2942b9e4553cb34ad"},".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java":{"bytes":166117,"sha256":"bc9f69fb711a3fa88cea4e44581fe786b31de32534fa44822af7b1c5dbc08984","git_blob":"a55c80e21fcf5bb0a85456c9d67cdae8fafbed87"},"addon/src/clientTest/java/com/huntersandgates/test/client/JourneyCharterAvailabilityObservation.java":{"bytes":26576,"sha256":"ade74e7425544760e2a09c1968042d7028ef79d73b3b555ac84812678598e3eb","git_blob":"d0233eff24a49df5fe9d6d4456c0ecd818f4ba8c"},"addon/build.gradle":{"bytes":72020,"sha256":"abefc6457a67a2780237562a93e6c8676d7fe1519de10a98995cbf9ab9b93887","git_blob":"b1f431953a5b49d5bac512632f17d335a1914977"},".github/workflows/phase6-combined157af-journey-charter-observation.yml":{"bytes":2301,"sha256":"47b03458286b134d9971e4e80f8b19892681746656380d453d13bbca126333bc","git_blob":"21634ce81d55353d93235d8c456428bbf178dfe0"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailAdmissionBoundaryObservationMixin.java":{"bytes":1839,"sha256":"762eb7c5f1a3d39b6e9b34093a96232ec9ea022f6da3df30ed482cec6b9ed09d","git_blob":"fe6c4225c6a822ad851e24bd97267ede279a3c1b"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailSimulatorRideObservationMixin.java":{"bytes":2042,"sha256":"96ac119755fed5ffd138b13ca10f9d23f1108df943dd575693f26c97d29bf5af","git_blob":"6d60bb436bb3d74c3ff3c5b1348697c89fa13a1b"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailProtocolObservationPlugin.java":{"bytes":3181,"sha256":"c2d950dc0aac802336a626358c9add17ef82d6551376f049db8fdc7b720bf61b","git_blob":"10e680bf7d391fe6d6a1fdae3db587097cd0f519"},"addon/src/clientTest/resources/huntersgates.client_test.rail_protocol_observation.mixins.json":{"bytes":534,"sha256":"ab989a2eb989ef74845582e72fd6f9ba829feb6985d9adbc0320742618b937c0","git_blob":"d17e7e20f3c598a6bac1658c4ba4827b7f7007ab"},"addon/src/clientTest/java/com/huntersandgates/test/client/RailAdmissionBoundaryObservation.java":{"bytes":31802,"sha256":"620546afb83f459d41a776b7926573eda29cfb3c53131406d6e3fc160a9dc4a4","git_blob":"69953c987e45ccec72e859372326875db6fd88bd"},"addon/src/clientTest/java/com/huntersandgates/test/client/RailPassengerProtocolObservation.java":{"bytes":64627,"sha256":"78a84fa6b18d0ed0fe09d6caf3522c6ca01b6126920678c2b8ba0f81d84a60d4","git_blob":"e8b763fb13f8b6d934776aee0b91d63b4056c632"},"addon/src/clientTest/java/com/huntersandgates/test/client/RailBoardingControllerObservation.java":{"bytes":31775,"sha256":"a016d74a09f5e541f18662be8fa711fcc802e31511873f4651ea7c851dc145e0","git_blob":"5ec8fcef1238577d08e899420fa7e8dca94e80b6"},".github/workflows/phase6-journey-rail-admission-controller.yml":{"bytes":2406,"sha256":"9b1ca9af852004da4fea591de49f75191b813c47dde26ec404134f96361174f7","git_blob":"c98d08af8c4aa9dca644272957901d8fdc1e25c8"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailPacketContentAccess.java":{"bytes":425,"sha256":"539db5aa68ae76805be0cce641438c19ba0cfe0b4c49cbb98fc680ec647ab8d3","git_blob":"bd3868263c25d3692e9b3499da4ad77f2f6fd4bf"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailTicketAdmissionObservationMixin.java":{"bytes":11429,"sha256":"6d1e30f816647cc2e6bed04b5cbf0d57a3c3e8f8142d60c68a90f99e356d7861","git_blob":"72436487192a08f1359043fcc698c80a9c5258bf"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailExitObservationMixin.java":{"bytes":1731,"sha256":"986f85fec221860da75df6b0db50fde6e5b03eddfbaaf46c23e03a720f24ae3a","git_blob":"8af282ed1d18c5363b22c8dab3ea23d6cf8f62b1"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java":{"bytes":10289,"sha256":"418b0fbe121c97d813d0e0178c60c7598214a37794cd5d17c21e07c6fe53c976","git_blob":"87b2b8dc610abf87df364d934b1272f2353c27ba"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailPacketDispatchObservationMixin.java":{"bytes":1862,"sha256":"a08e3b558506270b663ef10ac638856e7d1ea78b90b116528dd102483501a161","git_blob":"a5075be89d476b4875df0377739dc549cd2b0d1b"},".github/workflows/phase6-journey-rider-input.yml":{"bytes":2369,"sha256":"a3a3f23c27d44325da1ad0f15fb32ddbe14c89581303c125e99068343874b517","git_blob":"dd7b569c7c7618d6c29168c8df91d3fe64426e29"},"addon/src/main/java/com/huntersandgates/transport/service/PrivateAirService.java":{"bytes":22902,"sha256":"9d6cc28dbeb117c199663162d250b5f893b61859c47cdd3c6921c337bcbdbf19","git_blob":"f61ad89330e192bd3a483a2dc801cd69fbb734e6"},"addon/src/clientTest/java/com/huntersandgates/test/client/ModernSlowTickObservation.java":{"bytes":22107,"sha256":"90bbf1584910c0be16c7494a7c7a5d697cde28cda3a445c4364e81b2a4eb8d34","git_blob":"af646ba4f1d3cbf61b0d08145afc2912322e151e"},".github/workflows/phase6-flight-charter-observations.yml":{"bytes":2435,"sha256":"d19b8a722a1eaa0726eedd7cdc2ce58c0823ed28fe8a39210e1fc612b453a721","git_blob":"00aeefc2c8a5ec2b62976f37fdcbbae9bb2eb803"}};
const SELECTED=[["result.json","original-result.json.gz",16777216,"original_report",null],["diagnostic-watchdog-modern-smoke.txt","original-watchdog-modern-smoke.txt",1048576,"original_watchdog",null]];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1]),"derived-movement-sections.json.gz"];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("JOURNEY_MOVEMENT_REPORT_"+code);}
function need(x,c){if(!x)fail(c);}
function obj(x){return x!==null&&typeof x==="object"&&!Array.isArray(x);}
function keys(x,expected,c){need(obj(x),c+"_OBJECT");const a=Object.keys(x).sort(),b=expected.slice().sort();need(a.length===b.length&&a.every((x,i)=>x===b[i]),c+"_KEYS");}
function int(x,min,max,c){need(Number.isSafeInteger(x)&&x>=min&&x<=max,c);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!obj(a)||!obj(b))return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
function checkId(x,max,c){keys(x,["bytes","sha256","git_blob"],c);int(x.bytes,0,max,c+"_BYTES");need(SHA1.test(x.git_blob||"")&&SHA256.test(x.sha256||""),c+"_DIGEST");}
for(const key of ["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"])need(typeof U?.[key]==="function","PINNED_UTILITY_REQUIRED");
need(typeof decodeGzipBounded==="function","PINNED_32MIB_GZIP_DECODER_REQUIRED");
function rawFrame(frame){need(obj(frame)&&obj(frame.header)&&typeof frame.payload_base64==="string","FRAME_REQUIRED");const b=U.decodeBase64Strict(frame.payload_base64,frame.header.payload.bytes,LIMITS.payloadTotal);need(same(U.identityBytes(b),frame.header.payload),"FRAME_BYTES_HASH");return b;}
function pngFacts(raw){const sig=[137,80,78,71,13,10,26,10].every((v,i)=>raw[i]===v);const ihdr=sig&&raw.length>=33&&[0,0,0,13,73,72,68,82].every((v,i)=>raw[i+8]===v);const n=p=>raw[p]*16777216+raw[p+1]*65536+raw[p+2]*256+raw[p+3];return {png_signature_matches:sig,png_ihdr_dimensions:ihdr?{width:n(16),height:n(20)}:null};}
function validateExpected(e){
 need(obj(e)&&obj(e.originalSpec),"EXPECTED_REQUIRED");
 const s=e.originalSpec;need(s.ready===true&&same(s,{...FIXED_SPEC,ready:true}),"FIXED_FILLED_SPEC");
 need(SHA1.test(e.inspectionCommit||""),"EXPECTED_HELPER_COMMIT");
 int(e.inspectionRun,1,Number.MAX_SAFE_INTEGER,"EXPECTED_HELPER_RUN");int(e.inspectionJob,1,Number.MAX_SAFE_INTEGER,"EXPECTED_HELPER_JOB");
 checkId(e.readerLog,LIMITS.logBytes,"EXPECTED_SAVED_READER_LOG");
 return s;
}
function headerCheck(h,s,omitted){
 keys(h,["schema","name","source","run","job","artifact","payload","original","payload_format","transport_encoding"].concat(omitted?["reason"]:[]),"HEADER");
 need(h.schema===1&&ORDER.includes(h.name),"HEADER_NAME");
 need(h.source===s.source_commit&&h.run===s.run_id&&h.job===s.job_id&&h.artifact===s.artifact_id,"HEADER_SOURCE");
 const gz=h.name==="original-result.json.gz"||h.name==="derived-movement-sections.json.gz";
 need(h.payload_format===(gz?"gzip":"raw")&&h.transport_encoding==="base64","TRANSPORT_FORMAT");
 const max=h.name==="inspection.json"?LIMITS.summaryBytes:gz?LIMITS.payloadTotal:LIMITS.pngBytes;
 checkId(h.payload,max,"PAYLOAD_ID");checkId(h.original,gz?LIMITS.reportBytes:max,"ORIGINAL_ID");
 if(!gz)need(same(h.payload,h.original),"RAW_ORIGINAL_IDENTITY");
 if(omitted)need(h.reason==="aggregate_4MiB_payload_budget","OMISSION_REASON");
}
function reportBytesFromFrame(frame){
 need(frame?.header?.name==="original-result.json.gz"&&frame.header.payload_format==="gzip","REPORT_GZIP_FRAME");
 const raw=decodeGzipBounded(rawFrame(frame),frame.header.original);
 need(raw instanceof Uint8Array&&raw.length<=LIMITS.reportBytes&&same(U.identityBytes(raw),frame.header.original),"REPORT_GZIP_ORIGINAL_HASH");
 return raw;
}
function derivedSectionBytesFromFrame(frame){
 need(frame?.header?.name==="derived-movement-sections.json.gz"&&frame.header.payload_format==="gzip","DERIVED_GZIP_FRAME");
 const raw=decodeGzipBounded(rawFrame(frame),frame.header.original);
 need(raw instanceof Uint8Array&&raw.length<=LIMITS.reportBytes&&same(U.identityBytes(raw),frame.header.original),"DERIVED_GZIP_ORIGINAL_HASH");
 return raw;
}
function replayWholeSection(row,frame,report,source){
 const out={derived_document_bytes_verified:false,raw_original_report_available:report!==null,
  section_key:row.section_key,section_present:row.section_present,whole_value_replayed_from_original:false,native_acceptance_granted:false,
  scope:"Derived JSON is separate from the authoritative complete original report. Missing, stale, capped or unavailable original observer evidence is not absence of native calls."};
 if(!frame){out.parse={state:"not_transported"};return out;}
 const raw=derivedSectionBytesFromFrame(frame);out.derived_document_bytes_verified=true;
 let document;
 try{document=U.strictJson(U.decodeUtf8Strict(raw,LIMITS.reportBytes),LIMITS.reportBytes);}
 catch(error){out.parse={state:"strict_parse_unavailable",reason:String(error.message).slice(0,180),gzip_uncompressed_bytes_verified:true};return out;}
 need(obj(document),"DERIVED_DOCUMENT_OBJECT");
 keys(document,["schema","kind","source_commit","original_report","report_parse_available","section_key","section_present","scope"].concat(row.section_present===true?["section"]:[]),"DERIVED_DOCUMENT");
 need(document.schema===1&&document.kind==="derived_whole_journey_movement_report_section"&&document.source_commit===source,"DERIVED_DOCUMENT_SOURCE");
 need(same(document.original_report,row.source_report)&&document.report_parse_available===row.report_parse_available&&document.section_key===row.section_key&&document.section_present===row.section_present&&typeof document.scope==="string","DERIVED_DOCUMENT_METADATA");
 if(report!==null){
  const present=Object.prototype.hasOwnProperty.call(report,row.section_key);
  need(document.report_parse_available===true&&document.section_present===present,"WHOLE_SECTION_PRESENCE_REPLAY");
  if(present)need(same(document.section,report[row.section_key]),"WHOLE_SECTION_VALUE_REPLAY");
  out.whole_value_replayed_from_original=true;
 }
 out.parse={state:"strict_utf8_json_parsed",gzip_uncompressed_bytes_verified:true,raw_report_values_not_rewritten:true};
 return out;
}
function replayCaptureBinding(row,frame,report){
 const b=row.capture_binding;need(obj(b)&&b.report_pointer===row.report_pointer,"CAPTURE_BINDING");
 for(const key of ["report_parsed","record_present","normal_screenshot_entry_present","filename_matches","sha256_matches","png_signature_matches","dimensions_match_png_ihdr","record_matches_original_png"])need(typeof b[key]==="boolean","CAPTURE_BOOLEAN");
 const record=b.record;need(b.record_present===obj(record),"CAPTURE_RECORD_TYPE");
 const filename=b.record_present&&record.filename===row.name;
 const hash=b.record_present&&record.sha256===row.original.sha256;
 need(b.filename_matches===filename&&b.sha256_matches===hash,"CAPTURE_RECORDED_FILE_HASH");
 if(frame){
  const raw=rawFrame(frame),p=pngFacts(raw);need(b.png_signature_matches===p.png_signature_matches&&same(b.png_ihdr_dimensions,p.png_ihdr_dimensions),"PNG_HEADER_FACTS");
  const dims=b.record_present&&p.png_ihdr_dimensions!==null&&Number.isInteger(record.width)&&Number.isInteger(record.height)&&record.width===p.png_ihdr_dimensions.width&&record.height===p.png_ihdr_dimensions.height;
  need(b.dimensions_match_png_ihdr===dims&&b.record_matches_original_png===(filename&&hash&&dims),"PNG_RECORD_DIMENSIONS");
 }
 if(report!==null){
  const shots=report.screenshots,stem=row.name.slice(0,-4),recordOriginal=obj(shots)?shots[stem]:undefined;
  const present=obj(recordOriginal);need(b.report_parsed===true&&b.record_present===present,"RAW_REPORT_CAPTURE_MEMBERSHIP");
  need(b.normal_screenshot_entry_present===(obj(shots)&&Object.prototype.hasOwnProperty.call(shots,stem)),"RAW_REPORT_NORMAL_MEMBERSHIP");
  if(present){const selected={};for(const key of ["filename","width","height","sampled_colors","world_frame","sha256","view"])selected[key]=recordOriginal[key]??null;need(same(record,selected),"RAW_REPORT_CAPTURE_VALUES");}
 }
 return {name:row.name,report_pointer:row.report_pointer,raw_png_bytes_verified:!!frame,report_record_replayed_from_raw:report!==null,
  record_matches_original_png:b.record_matches_original_png,normal_screenshot_entry_present:b.normal_screenshot_entry_present,
  failed_capture:false,visual_acceptance_granted:false};
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_journey_movement_chunk_report_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.source_parent===s.source_parent&&r.source_role==="push_head"&&s.source_commit===s.event_head&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_job_conclusion==="failure"&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"ORIGINAL_FAILURE_NO_REPLAY");
 need(obj(r.original_run_snapshot)&&r.original_run_snapshot.terminal_required===true&&r.original_run_snapshot.status==="completed"&&r.original_run_snapshot.conclusion===s.run_conclusion,"TERMINAL_PUSH_RUN_SCOPE");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 need(same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"REVIEWED_FERRY_ARCHIVE_LIMITS");
 keys(scope,["native_acceptance_granted","original_job","strict_replay","archive","members"],"SCOPE");
 need(scope.native_acceptance_granted===false&&scope.original_job==="failure"&&scope.strict_replay==="not_requested"&&same(scope.archive,r.original_zip),"SCOPE_BINDING");
 need(Array.isArray(r.members)&&r.members.length>0&&r.members.length<=LIMITS.members&&scope.members===r.members.length,"MEMBER_COUNT");
 const members=new Map(),folded=new Set();let expanded=0;
 for(const m of r.members){
  keys(m,["name","directory","crc32","bytes","sha256","git_blob"],"MEMBER");
  need(typeof m.name==="string"&&m.name.length>0&&!m.name.startsWith("/")&&!/[\\:\x00-\x1f\x7f]/.test(m.name)&&!m.name.split("/").includes(".."),"MEMBER_NAME");
  const normalized=m.name.endsWith("/")?m.name.slice(0,-1):m.name;need(normalized.split("/").every(x=>x!==""&&x!=="."),"MEMBER_CANONICAL_NAME");
  need(!members.has(m.name)&&!folded.has(m.name.toLowerCase()),"MEMBER_DUPLICATE");
  need(typeof m.directory==="boolean"&&/^[0-9a-f]{8}$/.test(m.crc32),"MEMBER_KIND_CRC");
  checkId({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},LIMITS.memberBytes,"MEMBER_ID");
  if(m.directory)need(m.name.endsWith("/")&&m.bytes===0&&m.crc32==="00000000","DIRECTORY");
  else need(!m.name.endsWith("/"),"REGULAR_MEMBER_SLASH");
  expanded+=m.bytes;need(expanded<=LIMITS.expandedBytes,"EXPANDED_BOUND");members.set(m.name,m);folded.add(m.name.toLowerCase());
 }
 need(Array.isArray(r.canonical_collector_report_sources)&&r.canonical_collector_report_sources.length===Object.keys(CANONICAL).length,"CANONICAL_COUNT");
 const seenSources=new Set();
 for(const x of r.canonical_collector_report_sources){need(obj(x)&&typeof x.path==="string"&&!seenSources.has(x.path)&&CANONICAL[x.path]&&same({bytes:x.bytes,sha256:x.sha256,git_blob:x.git_blob},CANONICAL[x.path]),"CANONICAL_SOURCE_HASH");seenSources.add(x.path);}
 need(Array.isArray(r.selected_original_exports)&&r.selected_original_exports.length===SELECTED.length,"SELECTED_COUNT");
 const expectedNames=["inspection.json"];
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,limit,role,pointer]=SELECTED[i],row=r.selected_original_exports[i],m=members.get(name),gz=role==="original_report";
  need(obj(row)&&row.name===name&&row.output===output&&row.limit===limit&&row.role===role&&row.report_pointer===pointer,"SELECTED_FIXED_PATH");
  if(!m||m.directory){need(row.status==="missing"&&!frames.has(output)&&!omissions.has(output),"MISSING_MEMBER_STATUS");continue;}
  const id={bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob};
  need(same(row.original,id)&&row.retained_in_original_zip===true,"SELECTED_ORIGINAL_ID");
  if(m.bytes>limit){need(row.status==="portable_omitted"&&row.reason==="individual_export_bound"&&!frames.has(output)&&!omissions.has(output),"INDIVIDUAL_OMISSION");continue;}
  checkId(row.payload,gz?LIMITS.reportBytes+65536:LIMITS.pngBytes,"SELECTED_PAYLOAD_ID");
  need(row.payload_format===(gz?"gzip":"raw")&&row.retained_in_inspection_artifact===true,"SELECTED_PAYLOAD_FORMAT");
  if(gz&&row.payload.bytes>LIMITS.payloadTotal){need(row.status==="portable_omitted"&&row.reason==="compressed_export_bound"&&row.compressed_limit===LIMITS.payloadTotal&&!frames.has(output)&&!omissions.has(output),"COMPRESSED_OMISSION");continue;}
  need(row.status==="retained_in_inspection_artifact"&&row.portable_completion_requires_end_marker===true,"SELECTED_RETAINED");
  if(!gz)need(same(row.payload,id),"SELECTED_RAW_PAYLOAD");
  expectedNames.push(output);const f=frames.get(output)||omissions.get(output);need(f&&same(f.header.payload,row.payload)&&same(f.header.original,id),"SELECTED_FRAME_OR_OMISSION");
 }
 const derived=r.derived_observer_export,reportMember=members.get("result.json");
 const sourceReport=reportMember&&!reportMember.directory?{bytes:reportMember.bytes,sha256:reportMember.sha256,git_blob:reportMember.git_blob}:null;
 need(obj(derived)&&derived.output==="derived-movement-sections.json.gz"&&derived.role==="derived_whole_original_report_section"&&derived.section_key==="journey_movement_chunk_observation"&&derived.limit===LIMITS.reportBytes,"DERIVED_FIXED_SCOPE");
 need(same(derived.source_report,sourceReport)&&typeof derived.report_parse_available==="boolean"&&(derived.report_parse_available?typeof derived.section_present==="boolean":derived.section_present===null),"DERIVED_REPORT_BINDING");
 checkId(derived.original,Number.MAX_SAFE_INTEGER,"DERIVED_DOCUMENT_ID");
 if(derived.original.bytes>LIMITS.reportBytes){
  need(derived.status==="portable_omitted"&&derived.reason==="derived_export_bound"&&!frames.has(derived.output)&&!omissions.has(derived.output),"DERIVED_INDIVIDUAL_OMISSION");
 }else{
  checkId(derived.payload,LIMITS.reportBytes+65536,"DERIVED_PAYLOAD_ID");
  need(derived.payload_format==="gzip"&&derived.retained_in_inspection_artifact===true,"DERIVED_PAYLOAD_FORMAT");
  if(derived.payload.bytes>LIMITS.payloadTotal){
   need(derived.status==="portable_omitted"&&derived.reason==="compressed_export_bound"&&derived.compressed_limit===LIMITS.payloadTotal&&!frames.has(derived.output)&&!omissions.has(derived.output),"DERIVED_COMPRESSED_OMISSION");
  }else{
   need(derived.status==="retained_in_inspection_artifact"&&derived.portable_completion_requires_end_marker===true,"DERIVED_RETAINED");
   const f=frames.get(derived.output)||omissions.get(derived.output);
   need(f&&same(f.header.payload,derived.payload)&&same(f.header.original,derived.original),"DERIVED_FRAME_OR_OMISSION");
   expectedNames.push(derived.output);
  }
 }
 need(same(expectedNames,observed),"EXACT_EXPORT_ORDER_AND_ACCOUNTING");
 let report=null,reportOriginalVerified=false,reportParse={state:"not_transported",scope:"Raw report remains authoritative in the original ZIP or explicitly omitted gzip payload."};
 const reportFrame=frames.get("original-result.json.gz");
 if(reportFrame){
  const raw=reportBytesFromFrame(reportFrame);reportOriginalVerified=true;
  try{report=U.strictJson(U.decodeUtf8Strict(raw,LIMITS.reportBytes),LIMITS.reportBytes);need(obj(report),"REPORT_OBJECT");reportParse={state:"strict_utf8_json_parsed",gzip_original_bytes_verified:true,unrelated_numbers_rewritten:false};}
  catch(error){report=null;reportParse={state:"strict_parse_unavailable",reason:String(error.message).slice(0,180),gzip_original_bytes_verified:true,raw_bytes_retained:true,scope:"Lossless decompression and all original hashes passed. No permissive JSON/text conversion was substituted; report-membership replay remains unavailable."};}
 }
 const summary=r.original_result_summary;need(obj(summary),"RESULT_SUMMARY");
 const rm=members.get("result.json");need(summary.present===!!(rm&&!rm.directory),"RESULT_PRESENCE");
 if(rm&&!rm.directory)need(same(summary.original_report_identity,{bytes:rm.bytes,sha256:rm.sha256,git_blob:rm.git_blob}),"RESULT_ORIGINAL_IDENTITY");
 if(report!==null){
  for(const k of ["schema","status","source_commit","recorded_at","current_step","error","fixture"])need(same(summary[k],report[k]??null),"RESULT_SUMMARY_"+k);
  need(summary.source_matches===(report.source_commit===s.source_commit)&&summary.fixture_matches===(report.fixture==="modern_complete")&&summary.failure_status_matches===(report.status==="failed"),"RESULT_SUMMARY_MATCHES");
 }
 const captures=[];
 for(const row of r.selected_original_exports)if(row.status==="retained_in_inspection_artifact"){
  if(row.report_pointer!==null)captures.push(replayCaptureBinding(row,frames.get(row.output),report));
 }
 const derivedReplay=replayWholeSection(derived,frames.get(derived.output),report,s.source_commit);
 return {expectedNames,captures,reportParse,reportOriginalVerified,derivedReplay,expanded};
}
function parseHostedLog(log,expected){
 need(typeof log==="string"&&log.length<=LIMITS.logBytes,"LOG_CHAR_BOUND");const logBytes=U.encodeUtf8Strict(log);need(logBytes.length<=LIMITS.logBytes,"LOG_BYTE_BOUND");
 const s=validateExpected(expected);need(same(U.identityBytes(logBytes),expected.readerLog),"SAVED_READER_LOG_IDENTITY");
 const lines=log.split("\n");need(lines.length<=LIMITS.logLines,"LOG_LINE_BOUND");
 const frames=new Map(),omissions=new Map(),observed=[];let current=null,scope=null,scopeLine=null,consumed=0,lastRank=-1;
 function begin(text,omitted,line){
  const h=U.strictJson(text,LIMITS.headerChars);headerCheck(h,s,omitted);
  const rank=ORDER.indexOf(h.name);need(scope!==null&&rank>lastRank&&!frames.has(h.name)&&!omissions.has(h.name),"EXPORT_ORDER");lastRank=rank;observed.push(h.name);
  if(omitted){need(h.name!=="inspection.json"&&consumed+h.payload.bytes>LIMITS.payloadTotal,"AGGREGATE_OMISSION");omissions.set(h.name,{header:h,line});}
  else{need(observed.length!==1||h.name==="inspection.json","INSPECTION_FIRST");need(consumed+h.payload.bytes<=LIMITS.payloadTotal,"AGGREGATE_BOUND");consumed+=h.payload.bytes;current={header:h,chunks:[],length:0,lastLength:null,start:line};}
 }
 // A BOM is accepted only immediately before an anchored Actions timestamp, never inside payload bytes.
 const stamp=/^\uFEFF?\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01])T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?Z /;
 for(let i=0;i<lines.length;i++){
  let line=lines[i];if(line.endsWith("\r"))line=line.slice(0,-1);const m=stamp.exec(line),body=m?line.slice(m[0].length):line;
  if(body.startsWith("HG_RAIL_INSPECTION_FAILED ")){need(m,"FAILED_TIMESTAMP");fail("HOST_INSPECTION_FAILED");}
  if(body.startsWith("HG_RAIL_INSPECTION_SCOPE ")){need(m&&!current&&!scope&&observed.length===0,"SCOPE_ORDER");scope=U.strictJson(body.slice(25),LIMITS.headerChars);scopeLine=i+1;continue;}
  if(body.startsWith("HG_RAIL_ORIGINAL_BASE64_BEGIN ")){need(m&&!current,"NESTED_BEGIN_OR_TIMESTAMP");begin(body.slice(30),false,i+1);continue;}
  if(body.startsWith("HG_RAIL_ORIGINAL_PORTABLE_OMITTED ")){need(m&&!current,"OMISSION_TIMESTAMP");begin(body.slice(34),true,i+1);continue;}
  if(body.startsWith("HG_RAIL_ORIGINAL_BASE64_END ")){
   need(m&&current,"END_WITHOUT_BEGIN");const end=U.strictJson(body.slice(28),LIMITS.headerChars);keys(end,["name","bytes","sha256","git_blob","artifact"],"END");
   need(end.name===current.header.name&&end.artifact===s.artifact_id&&same({bytes:end.bytes,sha256:end.sha256,git_blob:end.git_blob},current.header.payload),"END_MATCH");
   const base64=current.chunks.join(""),raw=U.decodeBase64Strict(base64,current.header.payload.bytes,LIMITS.payloadTotal);need(same(U.identityBytes(raw),current.header.payload),"PAYLOAD_FULL_HASH");
   frames.set(end.name,{header:current.header,end,payload_base64:base64,start_line:current.start,end_line:i+1,payload_verified:true,header_original_bytes_verified:current.header.payload_format==="raw"});
   current=null;continue;
  }
  if(current){need(m&&body.length>0&&body.length<=1024&&/^[A-Za-z0-9+/]+={0,2}$/.test(body),"PAYLOAD_LINE");if(current.lastLength!==null)need(current.lastLength===1024,"NONFINAL_SHORT_CHUNK");current.chunks.push(body);current.lastLength=body.length;current.length+=body.length;need(current.length<=4*Math.ceil(current.header.payload.bytes/3),"PAYLOAD_ENCODED_BOUND");continue;}
  need(!/^HG_RAIL_(?:ORIGINAL_|INSPECTION_)/.test(body),"UNKNOWN_MARKER");
 }
 need(current===null&&scope!==null&&frames.has("inspection.json"),"INCOMPLETE_REQUIRED_TRANSPORT");
 const receipt=U.strictJson(U.decodeUtf8Strict(rawFrame(frames.get("inspection.json")),LIMITS.summaryBytes),LIMITS.summaryBytes);
 const facts=validateReceipt(receipt,s,expected,frames,omissions,scope,observed);
 return {schema:1,kind:"verified_original_failed_journey_movement_report_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  capture_binding_replay:facts.captures,raw_report_parse:facts.reportParse,gzip_original_bytes_verified:facts.reportOriginalVerified,derived_observer_section_replay:facts.derivedReplay,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","The complete original report bytes retain native_waits, runtime_cost, memory and movement observation values with their original snapshot/cap limits; the separately labeled derived observer document preserves its whole original value. The selected watchdog is a separate exact original member, when present.","Missing, stale, capped, parse-unavailable, individually oversized and aggregate-omitted evidence does not prove absent native calls.","No PNG payload is selected or decoded. Original archive member identities remain in the custody receipt.","No native gameplay, verifier replay, visual acceptance, later-leg completion or release qualification is granted."]};
}
function originalReportBytes(parsed){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_journey_movement_report_transport","PARSED_RESULT_REQUIRED");
 const frame=parsed.frames.find(x=>x.header.name==="original-result.json.gz");need(frame,"REPORT_NOT_TRANSPORTED");
 return reportBytesFromFrame(frame);
}
function derivedObserverBytes(parsed){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_journey_movement_report_transport","PARSED_RESULT_REQUIRED");
 const frame=parsed.frames.find(x=>x.header.name==="derived-movement-sections.json.gz");need(frame,"DERIVED_SECTION_NOT_TRANSPORTED");
 return derivedSectionBytesFromFrame(frame);
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,originalReportBytes,derivedObserverBytes,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934",gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"});
})

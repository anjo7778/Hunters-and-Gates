function checkCA2ModernBoatEvidence(input,G){
 const checks=[];function need(name,condition){if(!condition)throw Error(name);checks.push(name);}
 const pins={xml:"1d9effe3f3fa64e34ee06f46ac2837a28dcd3b75",source:"295fca0db22badc215732179236901419cd39d85",fixture:"1e5ccdb2715f6789aa63f5625775cd6d85a1dfc8",arrival:"e181532bbf909b08ba305702571b2380f7ebc0ed",adapter:"828c0f6a0eb7d7a27bd26f2527801b14434ed00c"};
 for(const[k,v]of Object.entries(pins))need("complete immutable "+k,G.blob(input[k])===v);
 need("actual test-merge source",JSON.parse(input.source).source_commit==="4249c1af89252c315faf63b328c1b3ab01365184");
 const cases=[...input.xml.matchAll(/<testcase\b[^>]*\/>|<testcase\b[^>]*>[\s\S]*?<\/testcase>/g)].map(x=>x[0]);
 need("1111 testcase entries",cases.length===1111);
 const names=cases.map(x=>x.match(/\bname="([^"]+)"/)?.[1]);need("1102 distinct names",names.every(Boolean)&&new Set(names).size===1102);
 const failures=cases.filter(x=>/<failure\b/.test(x));need("exactly one failure",failures.length===1);
 need("zero errors or skips",!/<(?:error|skipped)\b/.test(input.xml));
 const expected='<testcase classname="huntersgates:empty" name="nativeboatfleetusesactualboatmodeandcompletesitsroute" time="13.251"><failure message="(-5016347, -60, -4453915) Native BOAT did not traverse path: stage=2, depot=SUCCESSFUL/6/sidings1, progress=1211014.0..1211288.5, destination=true, returned=false, airborne=false"/></testcase>';
 need("complete exact failing-case literal",failures[0]===expected);
 need("boat 4000 harness bound",input.fixture.includes('@GameTest(template="empty",batch=BATCH,timeoutTicks=4000)\n    public static void nativeBoatFleetUsesActualBoatModeAndCompletesItsRoute(GameTestHelper helper){run(helper,TransportMode.BOAT,1_211_000);}'));
 need("original 3900 callback failure",input.fixture.includes('if(ticks[0]==(mode==TransportMode.AIRPLANE?6900:3900))helper.fail("Native "+mode+" did not traverse path: stage="'));
 need("destination latch uses original destination arrival",input.fixture.includes("if(NativePlatformArrival.matches(vehicle,simulator.platformIdMap.get(lastPlatform[0])))reached[0]=true;"));
 need("origin check follows destination latch",input.fixture.includes("if(reached[0]&&NativePlatformArrival.matches(vehicle,simulator.platformIdMap.get(firstPlatform[0])))returned[0]=true;"));
 need("reported progress is head X extrema",input.fixture.includes("if(head!=null&&vehicle.getIsOnRoute()){min[0]=Math.min(min[0],head.position().x());max[0]=Math.max(max[0],head.position().x());}"));
 need("returned required and airborne conditional",input.fixture.includes("if(departed[0]&&returned[0]&&max[0]-min[0]>180&&(mode!=TransportMode.AIRPLANE||airborne[0]))"));
 need("positive geometry span alone not success",1211288.5-1211014.0===274.5&&274.5>180);
 need("route A B A intact",input.fixture.includes("route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));route.getRoutePlatforms().add(new RoutePlatformData(b.getId()));route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));"));
 need("original max-one nonmanual siding and ten-second dwells",input.fixture.includes("siding.setMaxVehicles(1);siding.setUnlimitedVehicles(false);siding.setIsManual(false);")&&input.fixture.includes("a.setDwellTime(10000);b.setDwellTime(10000);"));
 need("finite non-repeating timetable untouched",input.fixture.includes("depot.setUseRealTime(false);depot.setRepeatInfinitely(false);")&&input.fixture.includes("for(int h=0;h<24;h++)depot.setFrequency(h,48);"));
 need("arrival requires nonnull current stopped on-route",input.arrival.includes("if(vehicle==null||platform==null||platform.getId()==0||vehicle.isMoving()||!vehicle.getIsOnRoute())return false;"));
 need("arrival door/direct-platform boundary",input.arrival.includes("if(extra.getDoorMultiplier()<=0)return false;")&&input.arrival.includes("if(extra.getThisPlatformId()==platform.getId())return true;"));
 need("arrival finite final-stop fallback is exact",input.arrival.includes("completed.getEndDistance()==stoppingPoint&&outgoing.getStartDistance()==stoppingPoint")&&input.arrival.includes("extra.getStopIndex()==outgoing.getStopIndex()")&&input.arrival.includes("platform.containsPos(completed.getOrderedPosition1())&&platform.containsPos(completed.getOrderedPosition2())"));
 return{schema:1,kind:"CA2_Native_Modern_actual_source_evidence_check",status:"PASS_BOUNDED_EVIDENCE_CHECK_NOT_NATIVE_ACCEPTANCE",checks:checks.length,passed:checks,inputs:pins,derived:{testcase_entries:1111,distinct_names:1102,failures:1,errors:0,skipped:0,head_x_span:274.5},scope:"Exact original XML and current source only. No native arrival operands, final vehicle state, original job log, runtime repair or outcome beyond the reported failure is inferred."};
}

#!/usr/bin/env python3
"""Static pinned class/field/operation validation, without loading Java classes."""
from pathlib import Path
import hashlib
import importlib.util
import json
import sys
import zipfile

ROOT=Path(__file__).resolve().parent
NATIVE=Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs/MTR-neoforge-4.1.0-beta.2+1.21.1.jar')
ADDON=Path('/dev/shm/phase6-native-core-collection-observation/original-addon.jar')
spec=importlib.util.spec_from_file_location('mtr_reader','/dev/shm/phase6-client-20261204/fa2-rail/read_mtr_methods.py')
reader=importlib.util.module_from_spec(spec);spec.loader.exec_module(reader)
from pure_class_reader import Reader


def class_fields(data):
    r=Reader(data);assert r.number(4)==0xcafebabe;r.take(4);count=r.number(2);cp=[None]*count;i=1
    while i<count:
        tag=r.number(1)
        if tag==1:cp[i]=r.take(r.number(2)).decode('utf-8','replace')
        elif tag in (3,4):r.take(4)
        elif tag in (5,6):r.take(8);i+=1
        elif tag in (7,8,16,19,20):r.take(2)
        elif tag in (9,10,11,12,17,18):r.take(4)
        elif tag==15:r.take(3)
        else:raise AssertionError(tag)
        i+=1
    r.take(6);r.take(r.number(2)*2);fields={}
    for _ in range(r.number(2)):
        flags,name,descriptor=r.number(2),cp[r.number(2)],cp[r.number(2)]
        for _ in range(r.number(2)):r.take(2);r.take(r.number(4))
        fields[name]={'descriptor':descriptor,'flags':flags}
    return fields


def identity(data):
    return {'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()}


def require_method(data,name,descriptor):
    owner,methods,_=reader.parse(data);code=methods[(name,descriptor)]
    return {'class':owner,'method':name,'descriptor':descriptor,'code_bytes':len(code),
            'code_sha256':hashlib.sha256(code).hexdigest()}


def main():
    native_bytes=NATIVE.read_bytes();addon_bytes=ADDON.read_bytes()
    assert hashlib.sha256(native_bytes).hexdigest()=='ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa'
    assert hashlib.sha256(addon_bytes).hexdigest()=='f049da19957ae748704af93fbbf941eeb451b0788cadccefb28ca88c9a5b3087'
    movement='(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V'
    player='Lnet/minecraft/server/level/ServerPlayer;'
    targets={
        'org/mtr/client/VehicleRidingMovement.class':[('sendUpdate','(Z)V'),('stopRiding','()V'),('movePlayer',movement)],
        'org/mtr/registry/RegistryClient.class':[('sendPacketToServer','(Lorg/mtr/packet/PacketHandler;)V'),('lambda$sendPacketToServer$6','([B)V')],
        'org/mtr/packet/PacketBufferSender.class':[('send','(Ljava/util/function/Consumer;Ljava/util/function/Consumer;)V'),('lambda$send$0','(Ljava/util/function/Consumer;[B)V')],
        'com/huntersandgates/transport/service/MtrTicketGuard.class':[('allowPacket','('+player+'Ljava/lang/String;)Z'),('reject','('+player+'JLjava/lang/String;)Z')],
        'com/huntersandgates/transport/service/TransportPassengerNetwork.class':[('disembark','('+player+'J)V'),('lambda$register$1','(Lcom/huntersandgates/transport/service/TransportPassengerNetwork$Exit;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V')],
    }
    records=[];all_text=[];loaded={}
    with zipfile.ZipFile(NATIVE) as native,zipfile.ZipFile(ADDON) as addon:
        assert 'version = "4.1.0-beta.2"' in native.read('META-INF/neoforge.mods.toml').decode()
        for path,methods in targets.items():
            raw=(native if path.startswith('org/mtr/') else addon).read(path);loaded[path]=raw
            rows=[require_method(raw,*method) for method in methods]
            records.append({'member':path,**identity(raw),'methods':rows})
            all_text.append(reader.disassemble(raw,{name for name,_ in methods}))
        fields=class_fields(loaded['org/mtr/client/VehicleRidingMovement.class'])
        expected={'ridingVehicleId':'J','ridingSidingId':'J','ridingVehicleCarNumber':'I','sendPositionUpdateTime':'J',
                  'ridingVehicleCooldown':'I','shiftHoldingTicks':'F','ridingVehicleX':'D','ridingVehicleY':'D','ridingVehicleZ':'D'}
        for name,descriptor in expected.items():
            assert fields[name]['descriptor']==descriptor and fields[name]['flags']&0x0008
        content_raw=native.read('org/mtr/packet/PacketRequestResponseBase.class')
        content=class_fields(content_raw)['content']
        assert content['descriptor']=='Ljava/lang/String;' and content['flags']&0x0010 and not content['flags']&0x0008
        fields_selected={k:fields[k] for k in expected}
    disasm=reader.disassemble(loaded['org/mtr/client/VehicleRidingMovement.class'],{'movePlayer'})
    timer=[x for x in disasm.splitlines() if ' putstatic ' in x and '.sendPositionUpdateTime:J' in x]
    clears=[x for x in disasm.splitlines() if ' putstatic ' in x and '.ridingVehicleId:J' in x]
    assert len(timer)==1 and len(clears)==2
    registry=reader.disassemble(loaded['org/mtr/registry/RegistryClient.class'],{'sendPacketToServer'})
    calls=[x for x in registry.splitlines() if ' invokevirtual ' in x and 'PacketBufferSender.send:(Ljava/util/function/Consumer;Ljava/util/function/Consumer;)V' in x]
    assert len(calls)==1
    # Refusal controls prove this audit does not silently accept a mismatched hook descriptor or field.
    refused=[]
    for name,descriptor in [('sendUpdate','()V'),('stopRiding','(Z)V'),('movePlayer','(JJI)V')]:
        try:require_method(loaded['org/mtr/client/VehicleRidingMovement.class'],name,descriptor)
        except KeyError:refused.append(name+descriptor)
        else:raise AssertionError('Wrong descriptor was accepted')
    assert fields['sendPositionUpdateTime']['descriptor']!='I'
    assert len(refused)==3
    report={'schema':1,'kind':'static_exact_mtr_observer_hook_targets','native_jar':identity(native_bytes),
            'compiled_addon_reference':identity(addon_bytes),'classes':records,'native_shadow_fields':fields_selected,
            'immutable_payload_field':content,'original_timer_write_sites':timer,'original_direct_clear_sites':clears,
            'original_send_operation_sites':calls,'wrong_descriptors_rejected':refused,
            'scope':'Pure Python class decoding only. Compiled addon reference is the original cb7 artifact; six relevant production sources are byte-identical at60b. This does not compile or execute the new observer.'}
    (ROOT/'target-binding.json').write_text(json.dumps(report,indent=2)+'\n')
    (ROOT/'selected-target-bytecode.txt').write_text('\n'.join(all_text))
    print(json.dumps({'classes':len(records),'methods':sum(len(r['methods']) for r in records),'shadow_fields':len(fields_selected),
                      'timer_writes':len(timer),'direct_clears':len(clears),'sender_operations':len(calls),'negative_controls':len(refused)+1}))


if __name__=='__main__':main()

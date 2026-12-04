from pathlib import Path
import hashlib, json, sys
sys.path.insert(0, '/dev/shm/phase6-client-20261204/native-entity-lifetime-review')
from pure_class_reader import parse

lengths = {i: 1 for i in range(256)}
for i in [0x10,0x12,0x15,0x16,0x17,0x18,0x19,0x36,0x37,0x38,0x39,0x3a,0xa9,0xbc]: lengths[i]=2
for i in [0x11,0x13,0x14,0x84,*range(0x99,0xa9),*range(0xb2,0xb9),0xbb,0xbd,0xc0,0xc1,0xc6,0xc7]: lengths[i]=3
for i in [0xb9,0xba,0xc8,0xc9]: lengths[i]=5
lengths[0xc5]=4
names={0x01:'aconst_null',0x02:'iconst_m1',0x03:'iconst_0',0x04:'iconst_1',0x09:'lconst_0',0x0a:'lconst_1',0x2a:'aload_0',0x2b:'aload_1',0x2c:'aload_2',0x2d:'aload_3',0x57:'pop',0x59:'dup',0x94:'lcmp',0x99:'ifeq',0x9a:'ifne',0x9b:'iflt',0x9c:'ifge',0x9d:'ifgt',0x9e:'ifle',0xa7:'goto',0xac:'ireturn',0xb0:'areturn',0xb1:'return',0xb2:'getstatic',0xb3:'putstatic',0xb4:'getfield',0xb5:'putfield',0xb6:'invokevirtual',0xb7:'invokespecial',0xb8:'invokestatic',0xb9:'invokeinterface',0xba:'invokedynamic',0xbb:'new',0xbd:'anewarray',0xc0:'checkcast',0xc1:'instanceof',0x12:'ldc',0x13:'ldc_w',0x14:'ldc2_w',0xc6:'ifnull',0xc7:'ifnonnull'}
cp_ops={*range(0xb2,0xbb),0xbb,0xbd,0xc0,0xc1,0x12,0x13,0x14}
def disassemble(data, selected):
    owner,methods,symbol=parse(data); result=[]
    for (name,descriptor),code in methods.items():
        if name not in selected: continue
        result.append(f'{owner}.{name}{descriptor} code_sha256={hashlib.sha256(code).hexdigest()} bytes={len(code)}')
        i=0
        while i<len(code):
            op=code[i]; n=lengths[op]
            if op in [0xaa,0xab]:
                a=i+1
                while a%4: a+=1
                if op==0xaa:
                    lo=int.from_bytes(code[a+4:a+8],'big',signed=True);hi=int.from_bytes(code[a+8:a+12],'big',signed=True);n=a-i+12+4*(hi-lo+1)
                else:n=a-i+8+8*int.from_bytes(code[a+4:a+8],'big')
            elif op==0xc4:n=6 if code[i+1]==0x84 else 4
            assert i+n<=len(code)
            args=code[i+1:i+n]; detail=''
            if op in cp_ops:detail=symbol(args[0] if op==0x12 else int.from_bytes(args[:2],'big'))
            elif op in [*range(0x99,0xaa),0xc6,0xc7]:detail='target='+str(i+int.from_bytes(args,'big',signed=True))
            result.append(f'{i:4} {names.get(op,hex(op)):16} {args.hex():12} {detail}');i+=n
        assert i==len(code)
    return '\n'.join(result)+'\n'

if __name__=='__main__':
    root=Path(__file__).resolve().parent
    for stem,methods in [('VehicleRidingMovement',['tick','startRiding','stopRiding','sendUpdate','isRiding']),('PacketUpdateVehicleRidingEntities',['create','runServerOutbound']),('UpdateVehicleRidingEntities',['update']),('Simulator',['isRiding','ride','stopRiding'])]:
        text=disassemble((root/(stem+'.class')).read_bytes(),set(methods))
        (root/(stem+'.selected-bytecode.txt')).write_text(text)
        print(text)

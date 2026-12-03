"""Convert pinned CC0 glTF geometry and selected authored animations into bounded skin frames.

No source scripts, donor Java, glTF extensions, external URIs or executable data are imported.
Skinning follows https://registry.khronos.org/glTF/specs/2.0/glTF-2.0.html.
Requires NumPy for offline conversion only; the game has no NumPy/glTF dependency.
"""
from pathlib import Path
import argparse,base64,hashlib,json,math,struct
import numpy as np

ROOT=Path(__file__).resolve().parents[1]
ANIMATIONS={
    'wolf':{'idle':'Idle','walk':'Walk','attack':'Attack'},
    'stag':{'idle':'Idle','walk':'Walk','attack':'Attack_Headbutt'},
    'bull':{'idle':'Idle','walk':'Gallop','attack':'Attack_Headbutt'},
    'frog':{'idle':'Idle','walk':'Run','attack':'Punch'},
    'dragon':{'idle':'Flying_Idle','walk':'Fast_Flying','attack':'Headbutt'},
    'goleling':{'idle':'Flying_Idle','walk':'Fast_Flying','attack':'Punch'},
}
DTYPES={5120:'i1',5121:'u1',5122:'<i2',5123:'<u2',5125:'<u4',5126:'<f4'}
COMPONENTS={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4,'MAT4':16}

class Source:
    def __init__(self,path,expected):
        raw=path.read_bytes()
        if hashlib.sha256(raw).hexdigest()!=expected:raise ValueError('Source differs from the reviewed CC0 candidate')
        self.g=json.loads(raw)
        if self.g.get('extensionsRequired'):raise ValueError('Unreviewed required glTF extensions')
        self.buffers=[]
        for item in self.g['buffers']:
            uri=item['uri']
            if not uri.startswith('data:application/octet-stream;base64,'):raise ValueError('External/unreviewed buffer URI')
            binary=base64.b64decode(uri.split(',',1)[1],validate=True)
            if len(binary)!=item['byteLength']:raise ValueError('Buffer size mismatch')
            self.buffers.append(binary)
        self.images=[]
        for item in self.g.get('images',[]):
            if item.get('mimeType')!='image/png' or 'bufferView'not in item:raise ValueError('Only embedded reviewed PNG atlases are accepted')
            view=self.g['bufferViews'][item['bufferView']];offset=view.get('byteOffset',0);data=self.buffers[view['buffer']][offset:offset+view['byteLength']]
            if data[:8]!=b'\x89PNG\r\n\x1a\n' or not all(1<=n<=2048 for n in struct.unpack('>II',data[16:24])):raise ValueError('PNG bounds')
            self.images.append(data)
        if len(self.images)>1:raise ValueError('This reviewed conversion supports a single original atlas')
    def accessor(self,index):
        a=self.g['accessors'][index]
        if 'sparse'in a or a.get('normalized'):raise ValueError('Unreviewed accessor encoding')
        view=self.g['bufferViews'][a['bufferView']];dtype=np.dtype(DTYPES[a['componentType']]);size=COMPONENTS[a['type']]
        count=a['count'];offset=view.get('byteOffset',0)+a.get('byteOffset',0);stride=view.get('byteStride',dtype.itemsize*size)
        if count>200000 or stride<dtype.itemsize*size or offset+(count-1)*stride+dtype.itemsize*size>len(self.buffers[view['buffer']]):raise ValueError('Accessor bounds')
        result=np.ndarray((count,size),dtype=dtype,buffer=self.buffers[view['buffer']],offset=offset,strides=(stride,dtype.itemsize)).copy()
        if not np.isfinite(result).all():raise ValueError('Non-finite accessor')
        return result

def slerp(a,b,alpha):
    a=a/np.linalg.norm(a);b=b/np.linalg.norm(b);dot=float(np.dot(a,b))
    if dot<0:b=-b;dot=-dot
    if dot>.9995:
        result=a+(b-a)*alpha;return result/np.linalg.norm(result)
    theta=math.acos(max(-1,min(1,dot)));return (a*math.sin((1-alpha)*theta)+b*math.sin(alpha*theta))/math.sin(theta)

def transform(t,r,s):
    x,y,z,w=r/np.linalg.norm(r)
    rotation=np.array([[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],
                       [2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],
                       [2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]])
    matrix=np.eye(4);matrix[:3,:3]=rotation@np.diag(s);matrix[:3,3]=t;return matrix

def bake(source,animation,skin,attachments=(),fps=20):
    g=source.g;nodes=g['nodes'];parents={child:i for i,n in enumerate(nodes)for child in n.get('children',[])}
    channels=[];duration=0
    for channel in animation['channels']:
        sampler=animation['samplers'][channel['sampler']];mode=sampler.get('interpolation','LINEAR')
        if mode not in {'LINEAR','STEP'}:raise ValueError('Cubic spline needs its own reviewed converter')
        times=source.accessor(sampler['input']).reshape(-1);values=source.accessor(sampler['output'])
        if len(times)!=len(values)or len(times)<1 or np.any(np.diff(times)<=0):raise ValueError('Invalid animation samples')
        duration=max(duration,float(times[-1]));channels.append((channel['target']['node'],channel['target']['path'],times,values,mode))
    if not 0<duration<=30:raise ValueError('Animation duration exceeds budget')
    inverse=source.accessor(skin['inverseBindMatrices']).reshape(-1,4,4).transpose(0,2,1)
    frames=[];frame_count=math.ceil(duration*fps)+1
    for moment in np.linspace(0,duration,frame_count):
        trs=[{'translation':np.array(n.get('translation',[0,0,0]),dtype=float),'rotation':np.array(n.get('rotation',[0,0,0,1]),dtype=float),'scale':np.array(n.get('scale',[1,1,1]),dtype=float)}for n in nodes]
        for node,path,times,values,mode in channels:
            if path not in {'translation','rotation','scale'}:raise ValueError('Unreviewed morph animation')
            upper=int(np.searchsorted(times,moment,side='right'));a=max(0,min(len(times)-1,upper-1));b=min(len(times)-1,upper)
            alpha=0 if a==b or mode=='STEP'else float((moment-times[a])/(times[b]-times[a]))
            trs[node][path]=slerp(values[a],values[b],alpha)if path=='rotation'else values[a]*(1-alpha)+values[b]*alpha
        globals={}
        def world(i):
            if i not in globals:
                n=nodes[i];local=np.array(n['matrix']).reshape(4,4).T if 'matrix'in n else transform(**{'t':trs[i]['translation'],'r':trs[i]['rotation'],'s':trs[i]['scale']})
                globals[i]=(world(parents[i])@local)if i in parents else local
            return globals[i]
        matrices=np.array([world(j)@inverse[k]for k,j in enumerate(skin['joints'])]+[world(j)for j in attachments])
        if not np.isfinite(matrices).all()or np.max(np.abs(matrices))>1000:raise ValueError('Unsafe skin frame')
        frames.append(np.round(matrices[:,:3,:].reshape(-1),5).tolist())
    return {'duration':round(duration,6),'frames':frames}

def convert(path,name,destination):
    candidate=next(a for a in json.loads((ROOT/'asset-library/candidates/creature-models.json').read_text())['assets']if a['name']==name)
    source=Source(path,candidate['sha256']);g=source.g
    if len(g['skins'])!=1 or len(g['skins'][0]['joints'])>64:raise ValueError('One reviewed bounded rig is required')
    mesh_nodes=[n for n in g['nodes']if 'mesh'in n]
    if len(mesh_nodes)>8 or any(n.get('skin',0)!=0 for n in mesh_nodes)or not any('skin'in n for n in mesh_nodes):raise ValueError('Unexpected mesh hierarchy')
    attachments=[i for i,n in enumerate(g['nodes'])if 'mesh'in n and 'skin'not in n]
    vertices=[];joints=[];weights=[];uv=[];triangles=[];offset=0
    primitives=[(i,n,p)for i,n in enumerate(g['nodes'])if 'mesh'in n for p in g['meshes'][n['mesh']]['primitives']]
    for node_index,node,primitive in primitives:
        if primitive.get('mode',4)!=4:raise ValueError('Triangle meshes only')
        attributes=primitive['attributes'];position=source.accessor(attributes['POSITION'])
        if 'skin'in node:joint=source.accessor(attributes['JOINTS_0']);weight=source.accessor(attributes['WEIGHTS_0'])
        else:
            joint=np.zeros((len(position),4),dtype=int);joint[:,0]=len(g['skins'][0]['joints'])+attachments.index(node_index)
            weight=np.zeros((len(position),4));weight[:,0]=1
        indices=source.accessor(primitive['indices']).reshape(-1)
        if joint.shape!=weight.shape or len(position)!=len(joint)or np.max(joint)>=len(g['skins'][0]['joints'])+len(attachments)or np.min(weight)<0 or np.max(np.abs(weight.sum(axis=1)-1))>.005 or np.max(indices)>=len(position):raise ValueError('Skin/triangle bounds')
        material=g['materials'][primitive['material']]['pbrMetallicRoughness'];color=material.get('baseColorFactor',[1,1,1,1])
        if 'baseColorTexture'in material:
            texture=material['baseColorTexture']
            if texture.get('texCoord',0)!=0 or g['textures'][texture['index']].get('source')!=0 or 'TEXCOORD_0'not in attributes:raise ValueError('Unreviewed material/UV mapping')
        texcoord=source.accessor(attributes['TEXCOORD_0'])if 'TEXCOORD_0'in attributes else np.zeros((len(position),2))
        uv.extend(np.round(texcoord,6).tolist())
        srgb=[round(255*(12.92*c if c<=.0031308 else 1.055*c**(1/2.4)-.055))for c in color[:3]];rgb=srgb[0]<<16|srgb[1]<<8|srgb[2]
        vertices.extend(np.round(position,6).tolist());joints.extend(joint.tolist());weights.extend(np.round(weight,6).tolist())
        triangles.extend([[int(a)+offset,int(b)+offset,int(c)+offset,rgb]for a,b,c in indices.reshape(-1,3)]);offset+=len(position)
    if len(vertices)>12000 or len(triangles)>10000:raise ValueError('Creature mesh exceeds reviewed rendering budget')
    animations={key:bake(source,next(a for a in g['animations']if a.get('name')==original),g['skins'][0],attachments)for key,original in ANIMATIONS[name].items()}
    result={'schema':1,'source_sha256':candidate['sha256'],'vertices':vertices,'joints':joints,'weights':weights,'triangles':triangles,'joint_count':len(g['skins'][0]['joints'])+len(attachments),'animations':animations}
    if source.images:result.update({'texture':name+'.png','uv':uv})
    data=(json.dumps(result,separators=(',',':'))+'\n').encode()
    if len(data)>4_000_000:raise ValueError('Converted asset exceeds the existing art size limit')
    destination.parent.mkdir(parents=True,exist_ok=True);destination.write_bytes(data)
    if source.images:destination.with_suffix('.png').write_bytes(source.images[0])
    print(name,len(vertices),'vertices',len(triangles),'triangles',len(data),'bytes',hashlib.sha256(data).hexdigest())
    return result

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('source_directory',type=Path);parser.add_argument('--name',choices=ANIMATIONS,default='wolf');parser.add_argument('--output',type=Path,required=True);args=parser.parse_args()
    convert(args.source_directory/(args.name+'.gltf'),args.name,args.output)

if __name__=='__main__':main()

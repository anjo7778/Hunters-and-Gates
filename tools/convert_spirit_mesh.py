"""Reproduce compact floating-weapon meshes from reviewed OBJ/MTL; does not download art."""
import argparse
import json
import math
from pathlib import Path


def convert(obj, mtl):
    colors = {}
    current = ""
    for line in mtl.splitlines():
        p = line.split()
        if not p: continue
        if p[0] == "newmtl": current = p[1]
        if p[0] == "Kd": colors[current] = list(map(float, p[1:4]))
    vertices, faces, material = [], [], ""
    for line in obj.splitlines():
        p = line.split()
        if not p: continue
        if p[0] == "v": vertices.append(list(map(float, p[1:4])))
        elif p[0] == "usemtl": material = p[1]
        elif p[0] == "f":
            indices = [int(v.split("/")[0]) - 1 for v in p[1:]]
            for i in range(1, len(indices)-1): faces.append(([indices[0], indices[i], indices[i+1]], material))
    if not vertices or not faces or len(faces) > 4096: raise ValueError("Invalid or oversized mesh")
    low = [min(v[i] for v in vertices) for i in range(3)]
    high = [max(v[i] for v in vertices) for i in range(3)]
    axis = max(range(3), key=lambda i: high[i]-low[i])
    scale = 1.5/(high[axis]-low[axis])
    center = [(a+b)/2 for a,b in zip(low, high)]
    def point(v):
        p = [(v[i]-center[i])*scale for i in range(3)]
        return [round(p[(axis+1)%3],6), round(p[(axis+2)%3],6), round(p[axis],6)]
    triangles=[]
    for face,material in faces:
        points=[point(vertices[i]) for i in face]
        a,b,c=points
        u=[b[i]-a[i] for i in range(3)];v=[c[i]-a[i] for i in range(3)]
        n=[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]]
        length=math.sqrt(sum(x*x for x in n));light=.45+.55*abs(sum(x*y for x,y in zip(n,[.3,.8,.5]))/max(length,1e-6))
        rgb=[min(255,int(255*x*min(1,light))) for x in colors.get(material,[.65,.75,.9])]
        triangles.append({"points":points,"color":rgb[0]<<16|rgb[1]<<8|rgb[2]})
    return json.dumps({"schema":1,"triangles":triangles},separators=(",",":"))+"\n"


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("obj",type=Path);parser.add_argument("mtl",type=Path);parser.add_argument("output",type=Path)
    args=parser.parse_args()
    # Preserve the committed derived-mesh byte format on every host.
    args.output.write_text(convert(args.obj.read_text(),args.mtl.read_text()),encoding="utf-8",newline="\r\n")

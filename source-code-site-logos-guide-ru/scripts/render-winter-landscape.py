"""Render tree and drift WebPs with Blender 4.x in background mode."""
import math
import random
from pathlib import Path

import bpy
from mathutils import Vector

rng = random.Random(37)
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete()
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 20
scene.cycles.use_denoising = False
scene.render.film_transparent = True
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "WEBP"
scene.render.image_settings.color_mode = "RGBA"
scene.render.image_settings.quality = 88
scene.world.color = (.34, .40, .52)
out = Path(__file__).resolve().parents[1] / "public/art/winter"

def material(name, rgb, metal=0, rough=.42):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = mat.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = (*rgb, 1)
    shader.inputs["Roughness"].default_value = rough
    shader.inputs["Metallic"].default_value = metal
    return mat

fir = [material("Needles", color) for color in [
    (.012,.066,.042),(.019,.12,.074),(.048,.18,.11),(.10,.24,.17)]]
ice = material("Snow", (.74,.85,.98))
gold = material("Brushed gold", (.83,.49,.15), .8,.22)
pearl = material("Pearl", (.87,.83,.68), .52,.21)
lamp = material("Warm light", (1,.56,.14))
shader = lamp.node_tree.nodes.get("Principled BSDF")
shader.inputs["Emission Color"].default_value = (1,.44,.10,1)
shader.inputs["Emission Strength"].default_value = 5

def mesh(name, verts, faces, mats):
    data = bpy.data.meshes.new(name)
    data.from_pydata(verts, [], faces)
    obj = bpy.data.objects.new(name, data)
    scene.collection.objects.link(obj)
    for mat in mats:
        data.materials.append(mat)
    return obj

def sphere(point, radius, mat):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=16,ring_count=12,radius=radius,location=point)
    obj=bpy.context.object
    obj.data.materials.append(mat)
    for p in obj.data.polygons:
        p.use_smooth=True

def aim(obj,target):
    obj.rotation_euler=(Vector(target)-obj.location).to_track_quat("-Z","Y").to_euler()

for pos,power,size in [((-4,-5,7),760,5),((4,1,7),1200,4),((3,-5,2),340,2)]:
    bpy.ops.object.light_add(type="AREA",location=pos)
    light=bpy.context.object
    light.data.energy,light.data.size=power,size
    aim(light,(0,0,2))
bpy.ops.object.camera_add(location=(0,-15,4.0))
cam=bpy.context.object
aim(cam,(0,0,2.52))
cam.data.type="ORTHO"
cam.data.ortho_scale=5.75
scene.camera=cam

# Each twig is a tapering fan of narrow, ridged needles.
verts,faces,shades=[],[],[]
def spray(start, end, size, icy):
    direction=(end-start).normalized()
    side=Vector((-direction.y,direction.x,0)).normalized()
    for i in range(50):
        t=rng.random()
        sign=1 if i%2 else -1
        root=start.lerp(end,t)
        tip=root+(direction*.6 + side*sign*.85 + Vector((0,0,rng.uniform(-.25,.48))))*size*(1.15-.72*t)
        width=direction*(.020+.011*(1-t))
        n=len(verts)
        verts.extend([root-width,root+width,root.lerp(tip,.43)+Vector((0,0,.026)),tip])
        faces.extend([(n,n+2,n+3),(n+2,n+1,n+3)])
        shade=4 if icy and t>.34 and rng.random()<.54 else rng.randrange(4)
        shades.extend([shade,shade])

for level in range(20):
    z=.48+.224*level
    length=1.56*(1-level/21)**.85
    count=20-level//2
    for j in range(count):
        a=math.tau*j/count+level*1.72+rng.uniform(-.075,.075)
        d=Vector((math.cos(a),math.sin(a),0))
        side=Vector((-d.y,d.x,0))
        base=Vector((0,0,z))
        tip=base+d*length*rng.uniform(.88,1.08)+Vector((0,0,-.17*length))
        for k in range(11):
            t=.04+k*.081
            root=base.lerp(tip,t)
            end=root+d*(.22+.12*(1-t))*length+side*((-1)**k)*(.37*(1-t)+.05)*length
            end.z+=.08+.05*t
            spray(root,end,.16+.08*(1-t), (j+level)%4==0)
tree=mesh("Frosted spruce",verts,faces,[*fir,ice])
for poly,shade in zip(tree.data.polygons,shades):
    poly.material_index=shade

# Spiral lights and alternating pearl / champagne baubles on branch tips.
for i in range(148):
    t=i/148
    z=.54+t*4.12
    a=t*math.tau*8
    r=1.58*(1-t*.95)**.86
    sphere((r*math.cos(a),r*math.sin(a),z),.026 if i%3 else .039,lamp)
for i in range(50):
    t=(i+.45)/50
    a=i*2.400
    r=1.51*(1-t*.93)**.86
    sphere((r*math.cos(a),r*math.sin(a),.44+t*4.2),.095-.044*t,gold if i%3 else pearl)
# Seat the topper above the highest needles, on the tree's vertical centreline.
tip_z = max(vertex.z for vertex in verts)
star_radius = .34
star_z = tip_z + star_radius * math.cos(math.pi/5) + .025
bpy.ops.mesh.primitive_cone_add(vertices=24, radius1=.044, radius2=.027,
                                depth=star_z-tip_z+.12,
                                location=(0, 0, (tip_z+star_z-.12)/2))
bpy.context.object.data.materials.append(gold)
rim = [(math.sin(i*math.pi/5)*r, 0, star_z+math.cos(i*math.pi/5)*r)
       for i,r in enumerate([star_radius, .15]*5)]
mesh("Tree topper", rim+[(0,-.12,star_z),(0,.08,star_z)],
     [(i,(i+1)%10,10) for i in range(10)]+[((i+1)%10,i,11) for i in range(10)], [gold])
aim(cam, (0,0,(star_z+star_radius)/2))
cam.data.ortho_scale = star_z+star_radius+.38
scene.render.resolution_x,scene.render.resolution_y=480,720
scene.render.filepath=str(out/"snow-tree.webp")
bpy.ops.render.render(write_still=True)

for obj in list(scene.objects):
    if obj.type=="MESH":
        obj.hide_render=True
# Broad windward slopes and asymmetrical crests. The central saddle keeps the
# ornaments readable while the snow rises towards the edges of the footer.
from mathutils import noise
for layer in range(3):
    verts,faces=[],[]
    for row in range(33):
        t=row/32
        for col in range(241):
            x=-10+col/12
            edge=(abs(x)/10)**1.35
            crest=.30*math.sin(x*.48+layer*2.7)+.095*math.cos(x*1.05-layer)+edge*.36
            ridge=math.sin(math.pi*t)**.82
            grain=noise.noise_vector(Vector((x*.65, t*1.7, layer*.78))).z
            z=-1.24+ridge*(1.16+crest)+.25*t+layer*.09+.06*grain*ridge
            verts.append((x,layer*1.42+t*1.55,z))
        if row:
            for col in range(240):
                i=row*241+col
                faces.append((i-241,i-240,i+1,i))
    bank=mesh("Wind-shaped snow",verts,faces,[ice])
    for p in bank.data.polygons:
        p.use_smooth=True
cam.location=(0,-16,3.8)
aim(cam,(0,1.8,.29))
cam.data.ortho_scale=19
scene.render.resolution_x,scene.render.resolution_y=1600,164
scene.render.filepath=str(out/"snowbanks.webp")
bpy.ops.render.render(write_still=True)

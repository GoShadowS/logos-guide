"""Blender 4.x: blender -b -P scripts/render-evergreen.py
Run again with -- --compact for narrow screens. Both compositions include the entire silhouette.
"""
import math
import random
import sys
from pathlib import Path

import bpy
from mathutils import Vector

compact = "--compact" in sys.argv
span = 17 if compact else 46
rng = random.Random(2027)
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete()
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 20
scene.cycles.use_denoising = False
scene.render.film_transparent = True
scene.render.image_settings.file_format = "WEBP"
scene.render.image_settings.color_mode = "RGBA"
scene.render.image_settings.quality = 87
scene.render.resolution_x = 960 if compact else 2400
scene.render.resolution_percentage = 100
scene.world.color = (.30, .32, .39)
scene.view_settings.view_transform = "AgX"

def material(name, color, metallic=0, rough=.35):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = mat.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = (*color, 1)
    shader.inputs["Metallic"].default_value = metallic
    shader.inputs["Roughness"].default_value = rough
    return mat

fir = [material("Spruce %d" % i, rgb) for i,rgb in enumerate([
    (.012,.066,.044),(.018,.11,.075),(.036,.16,.104),(.10,.24,.17)])]
bark = material("Twig", (.11,.052,.025))
gold = material("Champagne foil", (.85,.54,.22), .83,.20)
pearl = material("Porcelain", (.91,.83,.68), .42,.21)
lacquer = material("Lacquered glass", (.32,.17,.68), .66,.16)
enamel = material("Fluted glass", (.44,.09,.16), .46,.20)
bulb = material("Fairy lights", (1,.62,.22))
shader = bulb.node_tree.nodes.get("Principled BSDF")
shader.inputs["Emission Color"].default_value = (1,.48,.12,1)
shader.inputs["Emission Strength"].default_value = 6

def wire(points, radius, mat):
    data = bpy.data.curves.new("Filament", "CURVE")
    data.dimensions, data.bevel_depth, data.bevel_resolution = "3D", radius, 2
    spline = data.splines.new("POLY")
    spline.points.add(len(points)-1)
    for pt, co in zip(spline.points, points):
        pt.co = (*co, 1)
    obj = bpy.data.objects.new(mat.name,data)
    scene.collection.objects.link(obj)
    data.materials.append(mat)

def sphere(pos, radius, mat):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48,ring_count=32,radius=radius,location=pos)
    obj = bpy.context.object
    obj.data.materials.append(mat)
    for p in obj.data.polygons:
        p.use_smooth = True

# Individual triangular needles in one mesh. Two layers of fanned sprays
# leave breathing room between the branch ends and hanging ornaments.
verts,faces,indices = [],[],[]
def sprig(start,end):
    delta=end-start
    axis=delta.normalized()
    side=axis.cross(Vector((0,1,0))).normalized()
    front=axis.cross(side).normalized()
    wire([start,end],.013,bark)
    for j in range(125):
        t=rng.random()
        a=rng.uniform(0, math.tau)
        radial=side*math.cos(a)+front*math.sin(a)
        length=(.13+.14*(1-t))*rng.uniform(.8,1.35)
        root=start+delta*t
        tip=root+(axis*.55+radial*.8)*length
        width=axis.cross(radial)*.013
        n=len(verts)
        verts.extend([root-width,root+width,root+(tip-root)*.35+radial*.015,tip])
        faces.extend([(n,n+2,n+3),(n+2,n+1,n+3)])
        shade=rng.randrange(4)
        indices.extend([shade,shade])

def stem(t):
    return Vector(((t-.5)*span, .45, 1.25+.28*math.cos(t*math.tau*(2 if compact else 3))))

sprays = int(span*7)
for j in range(sprays+1):
    t=j/sprays
    base=stem(t)
    length=rng.uniform(.67,1.12)*(.47+.53*min(1, t*15, (1-t)*15))
    lean = -1 if t + rng.uniform(-.06,.06) < .50 else 1
    direction=Vector((lean*rng.uniform(.28,1),rng.uniform(-.75,.65),rng.uniform(-1.25,.78))).normalized()
    end=base+direction*length
    sprig(base,end)
    for k in range(5):
        root=base+(end-base)*(.15+k*.14)
        twig=direction*.52+Vector((rng.uniform(-.45,.45),rng.uniform(-.4,.4),rng.uniform(-.4,.4)))
        sprig(root,root+twig*length*.67)
mesh=bpy.data.meshes.new("Evergreen needles")
mesh.from_pydata(verts,[],faces)
obj=bpy.data.objects.new("Spruce canopy",mesh)
scene.collection.objects.link(obj)
for mat in fir:
    mesh.materials.append(mat)
for p,idx in zip(mesh.polygons,indices):
    p.material_index=idx

# Spun-glass ornaments with stamped collars, fine hanging cord and gold bands.
def ornament(x,z,r,mat,flutes=0,stretch=1):
    y=-.35
    v,f=[],[]
    for j in range(49):
        phi=j*math.pi/48
        for i in range(120):
            a=i*math.tau/120
            radius=r*math.sin(phi)*(1+.075*math.cos(flutes*a+phi*2) if flutes else 1)
            v.append((x+radius*math.cos(a),y+radius*math.sin(a),z+r*stretch*math.cos(phi)))
    for j in range(48):
        for i in range(120):
            n=j*120+i
            k=j*120+(i+1)%120
            f.append((n,n+120,k+120,k))
    m=bpy.data.meshes.new("Blown glass")
    m.from_pydata(v,[],f)
    o=bpy.data.objects.new("Bauble",m)
    scene.collection.objects.link(o)
    m.materials.append(mat)
    for p in m.polygons:
        p.use_smooth=True
    crown=z+r*stretch
    bpy.ops.mesh.primitive_cylinder_add(vertices=18,radius=r*.20,depth=.12,location=(x,y,crown+.015))
    bpy.context.object.data.materials.append(gold)
    wire([(x+.083*math.cos(i*math.tau/40),y,crown+.15+.09*math.sin(i*math.tau/40)) for i in range(41)],.014,gold)
    wire([(x,y,crown+.23),(x+.07,.25,stem(x/span+.5).z)],.011,gold)
    if not flutes:
        for h in [-.16,-.09,.22]:
            radius=r*math.sqrt(1-h*h)
            wire([(x+radius*math.cos(i*math.tau/96),y+radius*math.sin(i*math.tau/96),z+r*h) for i in range(97)],.011,gold)
# Space the hand-blown ornaments along the actual swag, with alternating drops.
positions = [.09,.29,.49,.73,.92] if compact else [.05,.14,.24,.31,.43,.54,.64,.76,.82,.94]
for i,t in enumerate(positions):
    x,_,z = stem(t)
    radius = [.32,.45,.25,.38,.30][i%5]
    finish = [pearl,lacquer,enamel,pearl,enamel][i%5]
    ornament(x,z-radius-[.68,.90,.55,.72][i%4],radius,finish,0 if i%3==1 else 12)

# The string has gentle hanging loops; each bulb sits on the actual cable.
cable=[]
for i in range(301):
    t=i/300
    p=stem(t)
    p.y-=.82
    p.z-=.36+.32*math.sin(t*math.pi*5)**2
    cable.append(p)
wire(cable,.012,gold)
for i in range(10,300,13):
    p=cable[i]
    wire([p,p+Vector((.015,-.015,-.09))],.014,gold)
    sphere(p+Vector((.015,-.015,-.12)),.038,bulb)

def aim(obj, target):
    obj.rotation_euler=(Vector(target)-obj.location).to_track_quat("-Z","Y").to_euler()
# Consecutive softboxes give the two outer tips the same studio light as the centre.
for centre in ([-5,5] if compact else [-18,-9,0,9,18]):
    for pos,power,size in [((-3,-4,6),780,6),((3,-3,3),440,4),((1,2,5),890,5)]:
        bpy.ops.object.light_add(type="AREA",location=(centre+pos[0],pos[1],pos[2]))
        light=bpy.context.object
        light.data.energy,light.data.size=power,size
        aim(light,(centre,0,.4))
# Frame the evaluated geometry with clear pixels on all four sides.
bpy.context.view_layer.update()
corners = [obj.matrix_world @ Vector(corner) for obj in scene.objects
           if obj.type in {"MESH","CURVE"} for corner in obj.bound_box]
left,right=min(p.x for p in corners),max(p.x for p in corners)
low,high=min(p.z for p in corners),max(p.z for p in corners)
cx,cz=(left+right)/2,(low+high)/2
bpy.ops.object.camera_add(location=(cx,-16,cz))
cam=bpy.context.object
aim(cam,(cx,0,cz))
cam.data.type,cam.data.ortho_scale="ORTHO",right-left+.32
scene.render.resolution_y=math.ceil(scene.render.resolution_x*(high-low+.30)/cam.data.ortho_scale)
scene.camera=cam
for theme,colors in {
    "dark": ((.23,.14,.61),(.29,.048,.095)),
    "light": ((.56,.035,.048),(.022,.24,.14)),
    "pickme": ((.70,.20,.34),(.90,.38,.45)),
    "v2": ((.018,.12,.65),(.16,.27,.39))
}.items():
    for mat,color in zip((lacquer,enamel),colors):
        mat.node_tree.nodes.get("Principled BSDF").inputs["Base Color"].default_value=(*color,1)
    scene.render.filepath=str(Path(__file__).resolve().parents[1]/"public/art/winter"/f"evergreen-{theme}{'-compact' if compact else ''}.webp")
    bpy.ops.render.render(write_still=True)

"""Render the four editions with blender -b -P scripts/render-winter.py.
Convert the resulting transparent PNGs to WebP for the site.
"""
import math
from pathlib import Path
import bpy
from mathutils import Vector

bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete()
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 40
scene.cycles.use_denoising = False
scene.render.resolution_x = 1280
scene.render.resolution_y = 456
scene.render.resolution_percentage = 100
scene.render.film_transparent = True
scene.world.color = (.4, .4, .4)

def material(name, color, metal, roughness):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = mat.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = (*color, 1)
    shader.inputs["Metallic"].default_value = metal
    shader.inputs["Roughness"].default_value = roughness
    return mat

silver = material("Satin silver", (.76, .83, .91), .8, .22)
snow = material("Porcelain", (.93, .95, 1), .15, .26)
accent = material("Enamel", (.1, .2, .8), .5, .2)
pine = material("Anodised fir", (.03, .12, .15), .68, .28)

def finish(mat, bevel=0):
    obj = bpy.context.object
    obj.data.materials.append(mat)
    if bevel:
        edge = obj.modifiers.new("Rounded edge", "BEVEL")
        edge.width, edge.segments = bevel, 4
        obj.modifiers.new("Normals", "WEIGHTED_NORMAL")
    return obj

def box(pos, size, mat, radius=.04):
    bpy.ops.mesh.primitive_cube_add(size=1, location=pos)
    obj = bpy.context.object
    obj.dimensions = size
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    return finish(mat, radius)

def ball(pos, radius, mat):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=radius, location=pos)
    bpy.ops.object.shade_smooth()
    return finish(mat)

def lathe(x, y, profile, mat, facets=72):
    verts = [(r*math.cos(i*math.tau/facets), r*math.sin(i*math.tau/facets), z)
             for r,z in profile for i in range(facets)]
    faces = [(j*facets+i, j*facets+(i+1)%facets, (j+1)*facets+(i+1)%facets, (j+1)*facets+i)
             for j in range(len(profile)-1) for i in range(facets)]
    mesh = bpy.data.meshes.new("Turned shell")
    mesh.from_pydata(verts, [], faces)
    obj = bpy.data.objects.new(mat.name, mesh)
    scene.collection.objects.link(obj)
    obj.location = (x,y,0)
    mesh.materials.append(mat)
    for poly in mesh.polygons:
        poly.use_smooth = facets > 16

def wire(points, radius, mat):
    data = bpy.data.curves.new("Bent wire", "CURVE")
    data.dimensions, data.bevel_depth, data.bevel_resolution = "3D", radius, 4
    line = data.splines.new("POLY")
    line.points.add(len(points)-1)
    for pt, co in zip(line.points, points):
        pt.co = (*co, 1)
    obj = bpy.data.objects.new(mat.name, data)
    scene.collection.objects.link(obj)
    data.materials.append(mat)

# Fluted star with a raised centre and a brushed metal back.
x, z = -4.18, 1.16
rim = [(x+math.sin(i*math.pi/5)*r, 0, z+math.cos(i*math.pi/5)*r)
       for i,r in enumerate([.76,.34]*5)]
mesh = bpy.data.meshes.new("Five point star")
mesh.from_pydata(rim+[(x,-.27,z),(x,.16,z)], [],
                 [(i,(i+1)%10,10) for i in range(10)]+[((i+1)%10,i,11) for i in range(10)])
star = bpy.data.objects.new("Star",mesh)
scene.collection.objects.link(star)
mesh.materials.append(silver)

# Ribboned parcel and twin loops.
x, y = -3.1,-.28
box((x,y,.45),(1.15,.88,.90),accent,.08)
box((x,y,.45),(.17,.90,.93),silver)
box((x,y,.45),(1.17,.16,.93),silver)
for side in [-1,1]:
    wire([(x+side*.21*(1-math.cos(a)),y+.06*math.sin(a),.94+.23*math.sin(a)+.11*(1-math.cos(a)))
          for a in [i*math.tau/60 for i in range(61)]],.038,silver)

# Three folded tiers of a faceted fir.
for radius,base,top in [(.94,.23,1.56),(.75,.92,2.14),(.52,1.57,2.64)]:
    lathe(-1.78,.42,[(.001,base),(radius,base+.07),(.012,top)],pine,12)
ball((-1.78,.42,2.65),.075,silver)

# Enamel bauble with a ribbed cap and wire eye.
x,y=-.62,-.48
ball((x,y,.57),.57,accent)
lathe(x,y,[(.16,1.09),(.15,1.24),(.08,1.25)],silver,14)
wire([(x+.11*math.cos(i*.1),y,1.32+.13*math.sin(i*.1)) for i in range(64)],.021,silver)

# Bell, rolled lower hem, clapper and suspension ring.
x,y=.56,.25
lathe(x,y,[(.46,.21),(.49,.24),(.46,.29),(.34,.38),(.29,.57),(.27,.83),(.2,.94),(.06,1)],silver)
ball((x,y,.19),.14,accent)
wire([(x+.11*math.cos(i*.1),y,1.09+.13*math.sin(i*.1)) for i in range(64)],.033,silver)

# Striped candy cane, with enamel segments following the bend.
x,y=1.62,.45
path=[(x,y,i*.05+.1) for i in range(33)]
path += [(x+.31*(1-math.cos(i*math.pi/48)),y,1.7+.31*math.sin(i*math.pi/48)) for i in range(1,49)]
wire(path,.10,snow)
for i in range(1,len(path)-2,7):
    wire(path[i:i+3],.103,accent)

# A folded-paper snowflake, each arm with two pairs of branches.
x,y,z=2.76,-.45,.64
for i in range(6):
    a=i*math.pi/3+.20
    def point(r, side=0):
        return (x+r*math.cos(a)-side*math.sin(a), y, z+r*math.sin(a)+side*math.cos(a))
    wire([point(0),point(.62)],.042,snow)
    for r in [.26,.42]:
        for side in [-1,1]:
            wire([point(r),point(r+.12,.14*side)],.029,snow)

# Lantern with porcelain candle and a pitched metal roof.
x,y=4.07,.26
box((x,y,.14),(.84,.72,.18),pine)
box((x,y,1.12),(.85,.74,.12),pine)
for dx in [-.34,.34]:
    for dy in [-.28,.28]:
        box((x+dx,y+dy,.65),(.045,.045,1),silver,.01)
lathe(x,y,[(.46,1.17),(.11,1.5)],pine,4)
lathe(x,y,[(.17,.2),(.17,.68),(.001,.68)],snow)
flame=ball((x,y,.77),.08,accent)
flame.scale.z=1.7
wire([(x+.12*math.cos(i*.1),y,1.56+.14*math.sin(i*.1)) for i in range(64)],.026,silver)

def aim(obj,target):
    obj.rotation_euler=(Vector(target)-obj.location).to_track_quat("-Z","Y").to_euler()
for pos,power,size in [((-4,-5,7),850,6),((3,3,6),1200,5),((4,-4,4),490,3)]:
    bpy.ops.object.light_add(type="AREA",location=pos)
    lamp=bpy.context.object
    lamp.data.energy,lamp.data.shape,lamp.data.size=power,"DISK",size
    aim(lamp,(0,0,1))
bpy.ops.object.camera_add(location=(2,-18,6))
cam=bpy.context.object
aim(cam,(0,0,1.32))
cam.data.type,cam.data.ortho_scale="ORTHO",10.35
scene.camera=cam

palettes={
    "dark": ((.23,.18,.88),(.054,.066,.14)),
    "light": ((.045,.32,.76),(.025,.25,.19)),
    "pickme": ((.91,.22,.46),(.52,.22,.35)),
    "v2": ((.016,.12,.87),(.034,.063,.12)),
}
out=Path(__file__).resolve().parents[1]/"public/art/winter"
for edition,(enamel,metal) in palettes.items():
    for mat,color in [(accent,enamel),(pine,metal)]:
        mat.node_tree.nodes.get("Principled BSDF").inputs["Base Color"].default_value=(*color,1)
    scene.render.filepath=str(out/f"{edition}.png")
    bpy.ops.render.render(write_still=True)

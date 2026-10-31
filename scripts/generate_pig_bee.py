#!/usr/bin/env python3
"""Crop the existing Pigmee and Minecraft 1.21.1 bee into both Pigbee renderers.

Requires Pillow, the Minecraft client resources jar and the mapped sources jar.
No face, stripe, wing or leg pixels are drawn by this script.
"""
import argparse
import io
import json
import re
import zipfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/pigmeecraft'
JAVA = ROOT / 'src/main/java/com/moakiee/pigmeecraft/integration/productivebees/client/PigBeeGeometry.java'


def vanilla_part(source, name):
    match = re.search(r'"' + name + r'"\s*,\s*CubeListBuilder\.create\(\)(.*?)'
                      r'PartPose\.(ZERO|offsetAndRotation|offset)(?:\((.*?)\))?', source, re.S)
    if not match:
        raise ValueError('Cannot find vanilla BeeModel part ' + name)
    builder, _, pose_args = match.groups()
    box = re.search(r'\.addBox\((.*?)\)', builder, re.S).group(1)
    values = [float(s) for s in re.findall(r'(-?\d+(?:\.\d+)?)F', box)]
    pose = [float(s) for s in re.findall(r'(-?\d+(?:\.\d+)?)F', pose_args or '')]
    uv = list(map(int, re.search(r'\.texOffs\((\d+),\s*(\d+)\)', builder).groups()))
    return dict(origin=values[:3], size=values[3:6], uv=uv,
                pivot=pose[:3] or [0,0,0], rotation=pose[3:] or [0,0,0],
                mirror='.mirror()' in builder, inflate=0.001 if 'cubedeformation' in box else 0)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n')


def uv_rects(u, v, w, h, d):
    # ModelPart DOWN is at Java Y-min: the visible top after the entity transform.
    return dict(top=(u+d,v,u+d+w,v+d), bottom=(u+d+w,v,u+d+2*w,v+d),
                west=(u,v+d,u+d,v+d+h), north=(u+d,v+d,u+d+w,v+d+h),
                east=(u+d+w,v+d,u+2*d+w,v+d+h), south=(u+2*d+w,v+d,u+2*d+2*w,v+d+h))


def face_image(image, face):
    x1,y1,x2,y2 = [round(v * image.width / 16) for v in face['uv']]
    patch=image.crop((min(x1,x2),min(y1,y2),max(x1,x2),max(y1,y2)))
    if x1>x2: patch=patch.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    if y1>y2: patch=patch.transpose(Image.Transpose.FLIP_TOP_BOTTOM)
    return patch


def pig_faces(image, element, head=False):
    faces={name:face_image(image,face) for name,face in element['faces'].items()}
    if head:
        # Keep z=2..7 at its original pixel width: the three-column ear plus margins.
        # Resampling this strip would erase the ear's center column.
        faces['east']=faces['east'].crop((8,0,13,8))
        faces['west']=faces['west'].crop((0,0,5,8))
        faces['up']=faces['up'].crop((0,0,8,5))
        faces['down']=faces['down'].crop((0,8,8,13))
        faces.pop('south')
    result={name:faces[name] for name in ['north','south'] if name in faces}
    # Block models and entity models have opposite X/Y handedness.
    for target,original in [('west','east'),('east','west')]:
        if original in faces: result[target]=faces[original]
    if 'up' in faces: result['top']=faces['up'].transpose(Image.Transpose.ROTATE_180)
    if 'down' in faces: result['bottom']=faces['down'].transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    return result


def paste_box(atlas, shape, faces):
    for face,bounds in uv_rects(*shape['uv'],*shape['size']).items():
        if face not in faces: continue
        bounds=tuple(round(n) for n in bounds)
        width,height=bounds[2]-bounds[0],bounds[3]-bounds[1]
        if width and height:
            atlas.paste(faces[face].resize((width,height),Image.Resampling.NEAREST),bounds[:2])


def build_geometry(pig_model, vanilla):
    original_body=next(e for e in pig_model['elements'] if e['name']=='body')
    original_nose=next(e for e in pig_model['elements'] if e['name']=='nose')
    assert original_body['from']==[4,2,2] and original_body['to']==[12,10,15]
    assert vanilla['body']['size']==[7,7,10], 'Review changed vanilla geometry before cropping'
    head=dict(uv=[0,0],origin=[-4,-4,-5],size=[8,8,5])
    abdomen=dict(uv=[0,14],origin=[-4,-4,0],size=[8,8,5])
    start,end=original_nose['from'],original_nose['to']
    nose=dict(uv=[32,0],origin=[8-end[0],6-end[1],start[2]-7],size=[b-a for a,b in zip(start,end)])
    bones=[dict(name='body',pivot=[0,18,0],cubes=[head,abdomen,nose])]
    legs=[]
    for i,leg in enumerate(e for e in pig_model['elements'] if e['name']=='leg'):
        start,end=leg['from'],leg['to']
        center_z=((start[2]+end[2])/2-8.5)*10/13
        shape=dict(uv=[32+8*i,6],origin=[8-end[0],6-end[1],center_z-(end[2]-start[2])/2],
                   size=[b-a for a,b in zip(start,end)])
        bones[0]['cubes'].append(shape)
        legs.append((shape,leg))
    for target,source_name in [('leftWing','left_wing'),('rightWing','right_wing'),('stinger','stinger')]:
        part=vanilla[source_name]
        shape={key:part[key] for key in ['origin','size','mirror','inflate']}
        shape['uv']=[0,32] if 'Wing' in target else [32,12]
        bones.append(dict(name=target,parent='body',pivot=part['pivot'],rotation=part['rotation'],cubes=[shape]))
    return bones,head,abdomen,nose,original_body,original_nose,legs


def geometry(bones):
    absolute={}
    geo=[]
    java=['package com.moakiee.pigmeecraft.integration.productivebees.client;', '',
          'import net.minecraft.client.model.geom.PartPose;',
          'import net.minecraft.client.model.geom.builders.*;', '',
          '/** Generated from the original Pigmee model and vanilla BeeModel by generate_pig_bee.py. */',
          'public final class PigBeeGeometry {', '    private PigBeeGeometry() {}', '',
          '    public static LayerDefinition createBodyLayer() {',
          '        MeshDefinition mesh = new MeshDefinition();',
          '        PartDefinition root = mesh.getRoot();']
    number=lambda n:f'{float(n):.7f}f'
    for bone in bones:
        name,parent=bone['name'],bone.get('parent')
        pivot=[a+b for a,b in zip(absolute.get(parent,[0,0,0]),bone['pivot'])]
        absolute[name]=pivot
        part=dict(name=name,pivot=[pivot[0],24-pivot[1],pivot[2]],cubes=[])
        if parent: part['parent']=parent
        rotation=bone.get('rotation',[0,0,0])
        if any(rotation): part['rotation']=[n*180/3.141592653589793 for n in rotation]
        builder='CubeListBuilder.create()'
        for shape in bone['cubes']:
            origin=[a+b for a,b in zip(pivot,shape['origin'])]
            dims=shape['size']
            cube=dict(origin=[origin[0],24-origin[1]-dims[1],origin[2]],size=dims,uv=shape['uv'])
            if shape.get('mirror'): cube['mirror']=True
            if shape.get('inflate'): cube['inflate']=shape['inflate']
            part['cubes'].append(cube)
            builder+=f"\n                .texOffs({shape['uv'][0]}, {shape['uv'][1]}).mirror({str(shape.get('mirror',False)).lower()})"
            args=', '.join(map(number,shape['origin']+dims))
            if shape.get('inflate'): args+=', new CubeDeformation('+number(shape['inflate'])+')'
            builder+='.addBox('+args+')'
        pose='PartPose.offsetAndRotation' if any(rotation) else 'PartPose.offset'
        pose_args=bone['pivot']+rotation if any(rotation) else bone['pivot']
        java += [f'        PartDefinition {name} = {parent or "root"}.addOrReplaceChild("{name}", {builder},',
                 '                '+pose+'('+', '.join(map(number,pose_args))+'));']
        geo.append(part)
    java += ['        return LayerDefinition.create(mesh, 64, 64);','    }','}','']
    JAVA.write_text('\n'.join(java))
    write_json(ASSETS/'geo/entity/pig_bee.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{
        'description':{'identifier':'geometry.pigmeecraft.pig_bee','texture_width':64,'texture_height':64,
                       'visible_bounds_width':3,'visible_bounds_height':2.5,'visible_bounds_offset':[0,0.75,0]},'bones':geo}]})
    # Vanilla BeeModel wing frequency/amplitude and resting yaw in Molang degrees.
    write_json(ASSETS/'animations/entity/pig_bee.animation.json',{'format_version':'1.8.0','animations':{
        'animation.bee.fly':{'loop':True,'animation_length':1,'bones':{
            'body':{'rotation':['query.is_on_ground ? 0 : -5.729578 - math.cos(query.life_time * 206.264806) * 4.5',0,0],
                    'position':[0,'query.is_on_ground ? 0 : math.cos(query.life_time * 206.264806) * 0.9',0]},
            'leftWing':{'rotation':[0,'query.is_on_ground ? 0 : -15',
                                    'query.is_on_ground ? 0 : -math.cos(query.life_time * 2406.4226) * 27']},
            'rightWing':{'rotation':[0,'query.is_on_ground ? 0 : 15',
                                     'query.is_on_ground ? 0 : math.cos(query.life_time * 2406.4226) * 27']}}},
        'animation.bee.attack':{'animation_length':0.3,'bones':{
            'body':{'rotation':{'0.0':[0,0,0],'0.15':[35,0,0],'0.3':[0,0,0]}}}}}})


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--minecraft-jar',type=Path,required=True)
    parser.add_argument('--minecraft-sources',type=Path,required=True)
    args=parser.parse_args()
    pig_model=json.loads((ASSETS/'models/block/pigmee_fumo.json').read_text())
    pig_texture=Image.open(ASSETS/'textures/block/pigmee_fumo.png').convert('RGBA')
    with zipfile.ZipFile(args.minecraft_sources) as source_jar:
        source=source_jar.read('net/minecraft/client/model/BeeModel.java').decode()
    vanilla={name:vanilla_part(source,name) for name in ['body','left_wing','right_wing','stinger']}
    bones,head,abdomen,nose,original_body,original_nose,legs=build_geometry(pig_model,vanilla)
    geometry(bones)
    with zipfile.ZipFile(args.minecraft_jar) as resources:
        for suffix in ['', '_angry', '_nectar', '_angry_nectar']:
            bee_texture=Image.open(io.BytesIO(resources.read('assets/minecraft/textures/entity/bee/bee'+suffix+'.png'))).convert('RGBA')
            atlas=Image.new('RGBA',(64,64))
            paste_box(atlas,head,pig_faces(pig_texture,original_body,head=True))
            paste_box(atlas,nose,pig_faces(pig_texture,original_nose))
            for shape,element in legs: paste_box(atlas,shape,pig_faces(pig_texture,element))
            body=vanilla['body']
            faces={name:bee_texture.crop(bounds) for name,bounds in uv_rects(*body['uv'],*body['size']).items()}
            faces['west']=faces['west'].crop((0,0,7,7))
            faces['east']=faces['east'].crop((3,0,10,7))
            for name in ['top','bottom']: faces[name]=faces[name].crop((0,0,7,7))
            faces.pop('north')
            paste_box(atlas,abdomen,faces)
            # Preserve complete original wing/stinger UV islands, including alpha.
            atlas.paste(bee_texture.crop((0,18,30,24)),(0,32))
            atlas.paste(bee_texture.crop((26,7,30,10)),(32,12))
            atlas.save(ASSETS/f'textures/entity/pig_bee/bee{suffix}.png')
            head_faces=pig_faces(pig_texture,original_body,head=True)
            head_uvs=uv_rects(*head['uv'],*head['size'])
            for side in ['north','east','west']:
                assert atlas.crop(head_uvs[side]).tobytes()==head_faces[side].tobytes(), side+' lost source pixels'
    print('Generated Pigbee from original Pigmee geometry/texels and vanilla BeeModel/bee textures.')


if __name__=='__main__': main()

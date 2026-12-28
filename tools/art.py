"""Original indexed pixel designs for Chemiera. All coordinates are in texture pixels."""
import colorsys
import math
from random import Random
from PIL import Image, ImageDraw

INK = '#17232d'
STEEL = '#93a5ae'
LIGHT = '#d9e0df'
BRASS = '#d89636'
SEA = '#31a79e'
ORE = dict(spodumene='#c6a2e6',sphalerite='#ca832e',nickel_copper_sulfide='#c39a51',bauxite='#c06d4b',mirabilite='#bef6fa',apatite_ore='#40b3b2',cinnabar='#e43336',limestone='#d4d1b7',perovskite='#725b87',titanomagnetite='#474969',pyrolusite='#744c47',realgar='#ff832a',argentite='#ccd7ec',rare_earth_ore='#87c574')
def tint(col,n):
    rgb=bytes.fromhex(col[1:])
    return '#'+''.join('%02x'%max(0,min(255,v+n)) for v in rgb)

def medium(k):
    fixed=dict(crude_oil='#403334',coal_tar='#403334',heavy_oil='#403334',diesel='#efbc43',vegetable_oil='#efbc43',premium_fuel='#cf962f',biodiesel='#cf962f',nitrogen='#93d8ec',liquid_air='#93d8ec',carbon_dioxide='#e8edf4',ammonia='#e8edf4',nitric_acid='#f6eb97')
    h=0
    for c in k: h=(h*31+ord(c))&0xffffffff
    return fixed.get(k,'#%06x'%(0x505050|((h*0x45d9f3b)&0xafafaf)))

def mat(k):
    for word,col in [('cobalt','#506fd2'),('pgm','#bcc0cd'),('lithium','#c6a2e6'),('spodumene','#c6a2e6'),('sphalerite','#de9b41'),('nickel','#8fb9a4'),('zinc','#adc5d2'),('copper','#d67e49'),('iron','#b07a68'),('titanium','#8bb1c5'),('gallium','#b7cae6'),('vanadium','#70959b'),('alumin','#b8d2d7'),('gold','#f6be4f'),('tin_','#b6c3cb'),('lead','#86799d'),('rare_earth','#79bd83'),('silver','#c1cce3'),('manganese','#656b89'),('carbon','#44505a'),('char_','#594942'),('ash','#a3978a'),('fertilizer','#82b452'),('calcium','#c4c5b2'),('lime','#dad1af'),('rubber','#425565'),('barium','#bbdace'),('potassium','#b4afdc'),('phosphate','#80c8b1'),('sodium','#c6d0da'),('sulf','#d4b956'),('ammonium','#c5dfe0'),('nitrogen','#83bbd7')]:
        if word in k:return col
    h=Random(k).random()
    return '#%02x%02x%02x'%tuple(int(255*x) for x in colorsys.hsv_to_rgb(h,0.39,0.81))

def bevel(d, box, base,edge=30):
    a,b,c,e=box
    d.rectangle(box,base)
    d.line([(a,e),(a,b),(c,b)],fill=tint(base,edge))
    d.line([(a,e),(c,e),(c,b)],fill=tint(base,-edge))

def noise(d,box,col,rng,n=9):
    a,b,c,e=box
    for y in range(b,e+1):
        for x in range(a,c+1):
            d.point((x,y),tint(col,rng.randint(-n,n)))

def save(im,root,name):
    f=root/(name+'.png')
    f.parent.mkdir(exist_ok=True,parents=True)
    im.save(f,optimize=False)

def rock(path):
    im=Image.new('RGBA',(16,16))
    rng=Random(path)
    d=ImageDraw.Draw(im)
    base={'asphalt':'#38424a','limestone':'#bbb69e','mirabilite':'#92aeb2','tunnel_segment':'#8d9395'}.get(path,'#686973' if path in ('perovskite','titanomagnetite','argentite') else '#807e79')
    noise(d,(0,0,15,15),base,rng,12)
    for _ in range(24):
        x,y=rng.randrange(16),rng.randrange(16)
        d.rectangle((x,y,x+rng.randrange(1,4),y+rng.randrange(0,2)),tint(base,rng.randrange(-20,20)))
    if path=='asphalt':return im
    if path=='tunnel_segment':
        d.rectangle((0,0,15,15),outline='#59616b')
        for x in (2,13):
            for y in (2,13):bevel(d,(x-1,y-1,x+1,y+1),STEEL)
        return im
    if path=='limestone':
        for y in (5,10,15):
            d.line([(0,y),(9,y),(10,y-1),(15,y-1)],fill='#aaa88f')
            d.line((1,y-1,8,y-1),fill='#d2cead')
        return im
    shade=ORE[path]
    if path=='spodumene':
        for x,y,n in [(1,5,4),(6,6,5),(10,13,6),(2,13,3),(13,4,3)]:
            d.line((x,y,x+2,y-n),tint(shade,-85),width=4)
            d.line((x,y,x+2,y-n),shade,width=2)
            d.line((x,y-1,x+2,y-n-1),tint(shade,45))
            d.point((x+2,y-n-1),'#fff2ff')
        return im
    if path=='sphalerite':
        for x,y in [(1,3),(5,2),(11,4),(6,9),(3,12),(12,12)]:
            d.polygon([(x-2,y),(x,y-2),(x+2,y-1),(x+3,y+2),(x,y+3)],'#5d412c')
            d.line((x-1,y,x+1,y-1), '#ffe085',width=2)
            d.line((x,y+2,x+2,y),shade,width=2)
        return im
    if path=='nickel_copper_sulfide':
        for xy in [[(0,4),(4,6),(9,2),(14,3)],[(2,14),(6,10),(11,11),(15,7)]]:
            d.line(xy,'#344741',width=5)
            d.line([(x,y+1) for x,y in xy],'#64ad99',width=2)
            d.line(xy,shade,width=2)
            for x,y in xy:d.line((x-1,y,x+1,y-1),'#ffe8a5')
        return im
    for x,y in [(3,3),(10,2),(7,8),(2,12),(12,12),(14,6)]:
        x+=rng.choice([-1,0,1]);y+=rng.choice([-1,0,1])
        for a,b in [(0,0),(1,1),(-1,1),(0,2)][:rng.randint(2,4)]:
            d.rectangle((x+a-1,y+b-1,x+a+1,y+b+1),tint(shade,-56))
        d.line((x-1,y+1,x+1,y-1),fill=tint(shade,15))
        d.line((x,y+2,x+1,y+1),fill=shade)
        d.point((x,y),tint(shade,62))
    return im

# Same 16-pixel grid, enamel ramps, recessed bolts and eight-step cycles as
# Machinera's tools/art/MachineSprites.java. All process motifs are drawn here.
DARK, RIM, WELL, CAST, GRAY, PALE, SHINE = (
    '#101822', '#202d3b', '#35455a', '#55677d', '#8396ac', '#baccdc', '#e7f5ff')
HOT = ('#7e2c25', '#d04822', '#ff862d', '#ffe174')
OCHRE = ('#6b3923', '#b06b35', '#edae51', '#ffeb93')
COPPER = ('#632f2b', '#ab5231', '#e7894f', '#ffcd8c')
WATER = ('#203e69', '#296bb6', '#4eb4f4', '#afeeff')
ICE = ('#17435e', '#218ba8', '#47d8e1', '#c2ffff')
JADE = ('#155250', '#1e9685', '#57dfad', '#c0ffd7')
RED = ('#661f36', '#b43341', '#f4554a', '#ffb380')
PAINT = {
    'pyrolyzer': HOT, 'molten_electrolyzer': HOT, 'dissolver': JADE,
    'slow_mill': OCHRE, 'crystallizer': ICE, 'vacuum_still': WATER,
    'freezer': ICE, 'polymer_press': RED, 'catalytic_pool': JADE,
    'filter': WATER, 'drilling_rig': OCHRE, 'distillation_tower': COPPER,
    'casing': (WELL, CAST, GRAY, PALE), 'condenser': ICE,
    'tower_segment': COPPER, 'reaction_chamber': JADE, 'electrode_block': HOT,
}
CHASSIS = {
    'steel': ('#344257', '#65778b', '#9aabbc', '#d9e6ef'),
    'graphite': ('#2c252e', '#514852', '#827981', '#c1b9b8'),
    'alloy': ('#273348', '#40526b', '#72869f', '#b9cee6'),
}
COMPONENTS = {'casing', 'tower_segment', 'condenser', 'reaction_chamber', 'electrode_block'}
LIQUIDS = {'dissolver', 'vacuum_still', 'filter', 'catalytic_pool', 'distillation_tower'}
ROTORS = {'dissolver', 'slow_mill', 'freezer'}


def chassis(k):
    if k in ('pyrolyzer', 'molten_electrolyzer', 'electrode_block', 'condenser'):
        return 'graphite'
    if k in ('drilling_rig', 'distillation_tower', 'vacuum_still', 'catalytic_pool',
             'tower_segment', 'reaction_chamber', 'casing'):
        return 'alloy'
    return 'steel'


def machine_faces(k, active=False):
    """Local texture names used by the cube models. North is the operator side."""
    bottom = 'machine_' + chassis(k) + '_bottom'
    if k in COMPONENTS:
        return dict(north=k, south=k, west=k, east=k, up=k+'_top', down=bottom)
    side = k + ('_side_active' if active else '_side')
    top = k + ('_top_active' if active and k in ROTORS else '_top')
    return dict(north=k+('_active' if active else '_front'), south=k+'_back',
                west=side, east=side, up=top, down=bottom)


def shell(k, face, frame=None):
    """Draw one industrial face. None means stopped, including for the first frame."""
    dark, mid, main, glint = PAINT[k]
    rim, edge, body, high = CHASSIS[chassis(k)]
    on = frame is not None
    t = frame or 0
    stroke = (0, 1, 2, 3, 3, 2, 1, 0)[t]
    im = Image.new('RGB', (16, 16), rim)
    draw = ImageDraw.Draw(im)

    def bar(x, y, w, h, color):
        draw.rectangle((x, y, x+w-1, y+h-1), color)

    def panel(x, y, w, h, top=PALE, base=GRAY, shadow=CAST):
        bar(x, y, w, h, shadow)
        bar(x, y, w-1, h-1, top)
        bar(x+1, y+1, w-2, h-2, base)

    def recess(x=2, y=3, w=12, h=10):
        panel(x, y, w, h, DARK, RIM, GRAY)
        bar(x+1, y+1, w-2, 1, '#16212e')

    def stamp(x, y, *rows):
        palette = dict(zip('#:osmaw1234', (DARK, RIM, WELL, CAST, GRAY, PALE, SHINE,
                                            dark, mid, main, glint)))
        for j, row in enumerate(rows):
            for i, mark in enumerate(row):
                if mark != '.':
                    draw.point((x+i, y+j), palette[mark])

    def louvers(y, count):
        for i in range(count):
            bar(4, y+2*i, 8, 1, RIM)
            bar(5, y+2*i, 6, 1, DARK)
            bar(4, y+2*i+1, 8, 1, GRAY)

    def sight_glass():
        for size, color in ((2, RIM), (3, PALE), (4, DARK), (5, dark)):
            draw.ellipse((size, size, 15-size, 15-size), fill=color)

    def rotor():
        sight_glass()
        for i in range(4):
            a = (i+t/8)*math.pi/2
            for r in (2, 3, 4):
                x, y = round(7.5+r*math.cos(a)), round(7.5+r*math.sin(a))
                bar(x, y, 1, 1, (glint if on else main) if r == 4 else PALE)
        panel(6, 6, 4, 4, SHINE, CAST, WELL)

    panel(1, 1, 14, 14, high, body, edge)
    bar(2, 2, 12, 1, tint(body, 12))
    bar(2, 13, 12, 1, tint(body, -15))
    for x in (1, 13):
        for y in (1, 13):
            bar(x, y, 2, 2, edge)
            bar(x, y, 1, 1, high)
            bar(x+1, y+1, 1, 1, rim)
    for x in (3, 11):
        bar(x, 0, 2, 1, edge)
        bar(x, 15, 2, 1, DARK)

    if face == 'down':
        panel(3, 3, 10, 10, CAST, '#788a9f', PALE)
        for y in (4, 11):
            bar(5, y, 6, 1, WELL)
    elif face == 'south':
        louvers(4, 4)
        bar(5, 12, 6, 1, mid)
    elif face in ('east', 'west'):
        if k in LIQUIDS:
            recess()
            for x, paint in ((4, PAINT[k]), (9, ICE if k != 'distillation_tower' else OCHRE)):
                bar(x, 4, 3, 8, paint[0])
                bar(x, 4, 1, 8, paint[1])
                bar(x, 4, 3, 1, PALE)
                if on:
                    bar(x, 4+(t if x == 4 else 7-t), 2, 1, paint[3])
            bar(3, 7, 10, 1, GRAY)
            bar(3, 8, 10, 1, CAST)
            if on:
                bar(4+t, 7, 1, 1, glint)
        elif k in ('pyrolyzer', 'molten_electrolyzer'):
            recess()
            for i in range(5):
                x = 3+i*2
                bar(x, 4, 1, 8, dark if on else WELL)
                if on:
                    height = (2, 3, 4, 3, 2, 1, 0, 1)[(t+3*i)%8]
                    bar(x, 9-height, 1, 3, mid)
                    bar(x, 10-height, 1, 1, main)
                bar(x+1, 4, 1, 8, CAST)
            bar(4, 3, 8, 1, mid)
            if k == 'molten_electrolyzer':
                bar(3, 7, 10, 1, COPPER[2])
                bar(3, 8, 10, 1, COPPER[0])
            if on:
                bar(4+t, 3, 1, 1, glint)
        else:
            panel(3, 3, 10, 10, CAST, '#8a9db1', PALE)
            bar(4, 4, 8, 2, '#b2c4d4')
            bar(4, 4, 3, 1, mid)
            bar(10, 4, 2, 1, JADE[3] if on else RIM)
            louvers(7, 3)
            if on:
                bar(4, 7, 8, 1, dark)
                bar(4+t, 7, 1, 1, glint)
    elif face == 'up':
        if k == 'slow_mill':
            recess()
            for i in range(4):
                for x, direction in ((3, -1), (9, 1)):
                    shade = (i+direction*t)%4
                    bar(x+i, 4, 1, 8, (PALE, GRAY, CAST, WELL)[shade])
                    for y in (4, 7, 10):
                        bar(x+i, y, 1, 1, (SHINE, PALE, GRAY, CAST)[shade])
            for x in range(3, 13, 3):
                draw.line((x, 13, x+1, 12), main)
            if on:
                bar(7, 4+t, 2, 1, glint)
        elif k in ROTORS or k == 'condenser':
            rotor()
        elif k in ('tower_segment', 'distillation_tower', 'vacuum_still',
                   'drilling_rig', 'reaction_chamber', 'catalytic_pool'):
            sight_glass()
            if k in ('reaction_chamber', 'catalytic_pool'):
                bar(7, 2, 2, 12, CAST)
                panel(6, 6, 4, 4, PALE, main, WELL)
            else:
                draw.ellipse((6, 6, 9, 9), fill=DARK)
        elif k in ('molten_electrolyzer', 'electrode_block'):
            recess()
            for x in (4, 9):
                bar(x, 3, 3, 9, WELL)
                for y in (4, 9):
                    panel(x, y, 3, 3, COPPER[3], COPPER[2], COPPER[0])
        else:
            panel(3, 3, 10, 10, CAST, GRAY, PALE)
            panel(4, 4, 8, 8, PALE, '#a5b6c8', CAST)
            if k in ('pyrolyzer', 'crystallizer'):
                louvers(5, 3)
            else:
                bar(5, 5, 6, 1, SHINE)
                bar(6, 10, 4, 1, CAST)
                bar(6, 11, 4, 1, mid)
    elif k == 'pyrolyzer':
        recess(2, 3, 12, 11)
        stamp(3, 3, '.aaaaaaaa.', 'asoossoosa', 'ms######sm', 'ms2ssss2sm',
              'ms######sm', '.osssssso.')
        for i in range(8):
            h = (1, 2, 1, 3, 2, 1, 2, 2)[(i+t)%8]
            bar(4+i, 9, 1, 3, WELL if i%2 else DARK)
            if on:
                bar(4+i, 12-h, 1, h, main if i%2 else mid)
                bar(4+i, 11, 1, 1, glint if h > 1 else main)
        bar(5, 12, 6, 1, mid if on else dark)
    elif k == 'molten_electrolyzer':
        recess(2, 3, 12, 11)
        bar(3, 9, 10, 4, mid if on else dark)
        bar(3, 9, 10, 1, glint if on else main)
        for x in (4, 9):
            stamp(x, 2, '432', '221', 'mos', 'so#', 'so#', 'so#', 'so#', 'oo#')
            if on:
                bar(x+1, 10, 1, 1, glint)
                bar(x+(t%2), 12-((t+x)%4), 1, 1, SHINE)
        if on:
            bar(3+t, 11, 1, 1, main)
    elif k == 'dissolver':
        recess(2, 3, 12, 11)
        bar(3, 7, 10, 6, dark)
        bar(3, 7, 10, 1, main)
        stamp(6, 2, 'aaaa', 'ssss', '.am.', '.am.', '.am.', '.am.', '.am.', '.am.')
        stamp(3, 4, '.ww', 'w..')
        width = (4, 3, 2, 1, 1, 2, 3, 4)[t]
        bar(8-width, 10, 2*width, 1, PALE)
        bar(7, 9, 2, 2, CAST)
        if on:
            bar(4+t, 7, 2, 1, glint)
            bar(4+(t+4)%8, 12-t%4, 1, 1, main)
    elif k == 'slow_mill':
        recess()
        stamp(3, 3, '33......33', '.2......2.')
        for x, sign in ((5, 1), (10, -1)):
            draw.ellipse((x-2, 5, x+2, 9), fill=CAST, outline=PALE)
            for j in (0, 2, 4, 6):
                a = sign*(t+j)*math.pi/4
                bar(x+round(2*math.cos(a)), 7+round(2*math.sin(a)), 1, 1, SHINE if j == 0 else GRAY)
            bar(x, 7, 1, 1, main)
        bar(4, 11, 8, 1, mid if on else WELL)
        if on:
            bar(4+t, 11, 1, 1, glint)
    elif k == 'crystallizer':
        recess(2, 3, 12, 11)
        bar(3, 9, 10, 3, dark)
        stamp(3, 4, '....4.....', '...432....', '.4.432..4.', '.32432143.',
              '.32432132.', '.32432132.', '..223212..')
        bar(4, 12, 8, 1, HOT[2] if on else HOT[0])
        if on:
            bar(4+t, 11, 1, 1, glint)
            bar(7, 4+stroke, 2, 1, SHINE)
            bar(11-t, 12, 1, 1, HOT[3])
    elif k == 'vacuum_still':
        recess()
        draw.ellipse((3, 4, 10, 11), fill=PALE, outline=CAST)
        stamp(4, 5, '..#...', '......', '#....#', '......', '......', '..ss..')
        draw.line((6, 8, 8+int(stroke > 1) if on else 4, 6+stroke//2), RED[1])
        bar(6, 8, 1, 1, DARK)
        bar(11, 4, 2, 8, dark)
        bar(11, 9, 2, 3, main)
        if on:
            bar(11, 4+t, 1, 1, glint)
    elif k == 'freezer':
        recess(2, 2, 12, 12)
        bar(3, 3, 10, 10, dark)
        stamp(3, 3, '....4....', '...343...', '.4..4..4.', '..43434..', '...4w4...',
              '..43434..', '.4..4..4.', '...343...', '....4....')
        bar(4, 12, 8, 1, main if on else CAST)
        if on:
            bar(4+t, 12, 1, 1, glint)
            bar(12, 4+t, 1, 1, main)
            bar(3, 11-t, 1, 1, main)
    elif k == 'polymer_press':
        recess(2, 3, 12, 11)
        for x in (3, 12):
            bar(x, 4, 1, 8, GRAY)
        bar(6, 3, 4, 2+stroke, CAST)
        bar(7, 3, 1, 2+stroke, PALE)
        bar(4, 5+stroke, 8, 1, main)
        bar(4, 6+stroke, 8, 1, mid)
        bar(5, 10, 6, 1, OCHRE[2] if on else dark)
        bar(4, 11, 8, 1, PALE)
        if on:
            bar(4+t, 5+stroke, 1, 1, glint)
    elif k == 'catalytic_pool':
        recess(2, 3, 12, 11)
        bar(3, 7, 10, 6, dark)
        bar(3, 7, 10, 1, glint if on else main)
        stamp(3, 4, '.ww....ww.', 'w........w')
        bar(6, 2, 4, 9, CAST)
        bar(7, 2, 2, 8, COPPER[1])
        for y in (4, 6, 8):
            bar(7, y, 2, 1, OCHRE[3] if on else COPPER[2])
        bar(6, 12, 4, 2, RIM)
        bar(7, 12, 2, 2, main if on else mid)
        if on:
            for x in (3, 5, 10, 12):
                bar(x, 12-(t+x)%8, 1, 1, glint if x%2 else main)
    elif k == 'filter':
        recess(2, 3, 12, 11)
        for x in (4, 7, 10):
            bar(x, 4, 2, 5, CAST)
            bar(x, 4, 1, 5, PALE)
            if on:
                bar(x, 4+(x+t)%5, 2, 1, main)
                bar(x, 9+(t+x)%3, 1, 1, glint)
        bar(3, 4, 10, 1, mid)
        bar(3, 12, 10, 1, main if on else dark)
        if on:
            bar(4+t, 12, 1, 1, glint)
    elif k == 'drilling_rig':
        recess(2, 2, 12, 12)
        for x in (3, 11):
            stamp(x, 3, '3s', 's3', '3s', 's3', '3s', 's3', '3s', 's3', '3s', 's3')
        bar(6, 3, 4, 7, CAST)
        for y in range(3, 10):
            bar(6+(10-y+t)%4, y, 1, 1, SHINE)
        stamp(5, 9, '333333', '.4222.', '..32..')
        if on:
            bar(4+t, 12, 1, 1, glint)
    elif k == 'distillation_tower':
        recess(2, 2, 12, 12)
        bar(4, 3, 4, 10, mid)
        bar(4, 3, 8, 1, main)
        bar(11, 3, 1, 4, ICE[2])
        bar(9, 10, 4, 3, WATER[1])
        for y in (5, 8, 11):
            bar(3, y, 6, 1, main)
            bar(4, y, 2, 1, glint)
        if on:
            bar(6, 11-t, 1, 1, glint)
            bar(11, 7+t%4, 1, 1, ICE[3])
            bar(4, 12, 4, 1, HOT[2])
    elif k == 'casing':
        panel(3, 3, 10, 10, WELL, GRAY, PALE)
        panel(4, 4, 8, 8, PALE, '#94a8be', CAST)
        for x in (4, 10):
            bar(x, 6, 2, 4, WELL)
            bar(x, 6, 2, 1, SHINE)
    elif k == 'reaction_chamber':
        sight_glass()
        bar(5, 8, 6, 1, main)
        stamp(5, 5, '.ww.', 'w...', '....', '....', '.2.3')
    elif k == 'tower_segment':
        recess(2, 2, 12, 12)
        for x in (4, 9):
            bar(x, 0, 3, 16, mid)
            bar(x, 0, 1, 16, main)
        for y in (3, 10):
            panel(2, y, 12, 3, PALE, GRAY, CAST)
    elif k == 'condenser':
        recess()
        for y in (4, 6, 8, 10):
            bar(3, y, 10, 1, main)
            bar(3 if y%4 else 12, y+1, 1, 1, mid)
            bar(5, y, 2, 1, glint)
    elif k == 'electrode_block':
        recess(2, 2, 12, 12)
        for x in (3, 7, 11):
            bar(x, 3, 2, 10, DARK)
            bar(x, 3, 1, 9, CAST)
            bar(x, 3, 2, 2, COPPER[2])
            bar(x, 3, 1, 1, COPPER[3])
        bar(3, 9, 10, 1, mid)
    else:
        raise ValueError('Missing Chemiera machine design: '+k)
    return im


def machine_art(root, k, emitted):
    for active in (False, True):
        for face, texture in machine_faces(k, active).items():
            if texture in emitted:
                continue
            emitted.add(texture)
            path = 'block/' + texture
            if not active:
                save(shell(k, face), root, path)
                continue
            sheet = Image.new('RGB', (16, 128))
            for t in range(8):
                sheet.paste(shell(k, face, t), (0, t*16))
            save(sheet, root, path)
            (root / (path + '.png.mcmeta')).write_text('{"animation":{"frametime":2}}\n', encoding='utf8')


def pump_art(root):
    # The pumpjack's moving beam uses world-aligned UVs. Ribbed profiles give
    # small parts one bright edge at any height along the stroke.
    for material, tones in {
        'iron': (CAST, GRAY, PALE), 'rail': (DARK, RIM, WELL),
        'yellow': OCHRE[:3], 'piston': (GRAY, PALE, SHINE),
    }.items():
        im = Image.new('RGB', (16, 16), tones[1])
        draw = ImageDraw.Draw(im)
        for x in range(0, 16, 4):
            draw.line((x, 0, x, 15), tones[2])
            draw.line((x+3, 0, x+3, 15), tones[0])
        draw.rectangle((0, 0, 15, 15), outline=tones[0])
        save(im, root, 'block/pump_' + material)
    for active in (False, True):
        im = Image.new('RGB', (16, 16), RIM)
        d = ImageDraw.Draw(im)
        d.line((1, 0, 14, 0), PALE)
        d.line((1, 3, 14, 3), CAST)
        for x in (2, 5, 8):
            d.line((x, 2, x+1, 1), OCHRE[2])
        d.rectangle((11, 1, 13, 1), JADE[3] if active else OCHRE[1])
        d.rectangle((11, 2, 13, 2), JADE[1] if active else OCHRE[0])
        save(im, root, 'block/pump_panel' + ('_active' if active else ''))


def sprite(name,kind,idx):
    im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
    rng=Random(name)
    a=mat(name)
    dark=tint(a,-58);light=tint(a,52)
    r=d.rectangle;P=d.polygon;L=d.line;E=d.ellipse
    def metal(box,col=STEEL):
        x,y,u,v=box;r((x-1,y-1,u+1,v+1),INK);bevel(d,box,col)
    if kind in ['bucket','cell']:
        col=medium(name.rsplit('_',1)[0])
        if kind=='bucket':
            P([(1,4),(14,4),(12,14),(3,14)],fill='#95a5b4',outline=INK)
            r((4,7,11,13),'#526579');r((5,8,10,12),col)
            L((3,7,4,12),fill=LIGHT);E((1,1,14,7),STEEL,outline=INK)
            E((3,2,12,5),col);L((5,3,8,3),fill=tint(col,45))
            L((6,10,9,10),fill=LIGHT if idx%2 else INK)
        else:
            metal((5,2,10,13),'#617682');r((5,5,10,11),col)
            L((6,5,6,10),fill=tint(col,53));metal((4,2,11,3),STEEL);metal((4,12,11,13),STEEL)
            r((8,1,10,1),BRASS)
        return im
    if kind=='armor':
        a=BRASS if name.startswith('quantum') else SEA
        if name.endswith('helmet'):
            P([(1,10),(1,5),(5,1),(11,1),(14,4),(14,12),(11,14),(8,12),(5,14),(3,13)],'#657686',INK)
            L((2,6,4,3,10,2,13,5),fill=LIGHT,width=2)
            r((1,6,14,7),a);r((4,8,12,11),INK);L((5,8,11,8),fill='#7bfbf2');metal((7,11,10,13))
        elif name.endswith('chestplate'):
            P([(1,3),(4,1),(6,3),(9,3),(11,1),(14,3),(15,7),(12,8),(12,14),(3,14),(3,8),(0,7)],'#637785',INK)
            for x in (1,10):
                metal((x,3,x+4,6),a)
                metal((3 if x==1 else 9,7,6 if x==1 else 12,10),STEEL)
            r((7,5,8,13),INK);r((7,7,8,8),'#c8ffea');L((4,12,11,12),fill=a)
        else:
            boots=name.endswith('boots')
            if not boots:metal((3,2,12,5))
            for x in (2,9):
                metal((x,6 if boots else 5,x+4,13),a)
                metal((x,8,x+4,10),STEEL)
                if boots:metal((x-1,11,x+4,13),'#536775')
            if not boots:r((6,3,9,4),a)
        return im
    if kind=='vehicle':
        metal((2,11,13,13),'#435665')
        for x in (3,6,9,12):d.point((x,12),LIGHT)
        metal((4,7,12,9),BRASS);metal((5,4,9,7),'#58a3ac');r((4,3,10,4),BRASS)
        if name=='tunnel_borer':
            metal((2,6,12,10),STEEL);E((0,4,6,13),BRASS,outline=INK);r((2,6,3,11),INK)
        if name=='excavator':
            L([(9,7),(12,1),(15,7)],fill=INK,width=3);L([(9,7),(12,1),(15,7)],fill='#ffbf45');r((12,7,15,8),STEEL)
        if name=='bulldozer':P([(1,7),(3,7),(3,11),(5,13),(1,13)],BRASS,INK)
        if name=='road_roller':E((0,8,7,15),STEEL,outline=INK);E((2,10,5,13),BRASS,outline=INK)
        return im
    if name=='pipette':
        L((1,14,13,2),fill=INK,width=3);L((1,14,13,2),fill='#a7e3ef');E((9,1,14,6),SEA,outline=INK);L((5,7,8,10),fill=STEEL)
    elif name in ('prospector','detector','sensor','assembler','drive_conversion_kit'):
        a=BRASS if name in ('drive_conversion_kit','assembler') else SEA
        metal((3,4,12,13));metal((4,5,11,9),INK);L([(5,8),(6,8),(7,6),(9,8),(10,7)],fill='#92ffcf')
        r((5,11,7,12),a);r((9,11,10,12),INK);metal((10,1,11,3),a)
    elif name in ('copper_clad_board','etched_board'):
        metal((2,3,13,12),'#395d50')
        r((3,4,12,11),'#cb733f' if name=='copper_clad_board' else '#26685c')
        if name=='etched_board':
            for i in (0,3,6):
                L((4+i,11,4+i,8,6+i,6,6+i,4),'#f2b56c')
                r((3+i,10,4+i,11),'#ffe5a2')
            L((3,6,4,6,4,4),'#db8344')
        else:
            L((3,4,12,4),'#ffca89');L((4,10,9,5),'#e9965a',width=2)
    elif name in ('lfp_cathode','nmc_cathode','lead_positive_mix','battery_separator','lithium_cell_kit'):
        col={'lfp_cathode':'#4e8877','nmc_cathode':'#686cb1','lead_positive_mix':'#755d59',
             'battery_separator':'#bfcbd3','lithium_cell_kit':'#469ba8'}[name]
        metal((5,5,13,13),tint(col,-30));metal((2,3,11,12),col)
        for y in range(5,12,2): L((3,y,9,y),tint(col,45))
        if name!='battery_separator':metal((4,1,6,2),BRASS)
        if name=='nmc_cathode':
            for x,c in ((4,'#81c49b'),(6,'#ccb390'),(8,'#a2c8ff')): r((x,6,x+1,9),c)
    elif name in ('dry_manganese_pack','dry_battery_pack','legacy_lithium_iron_phosphate_battery','legacy_ternary_lithium_battery','legacy_lead_acid_battery'):
        metal((2,4,13,13),'#586478');metal((3,2,5,4),'#dd7b4d');metal((10,2,12,4),LIGHT)
        for x in (4,7,10):metal((x,6,x+1,11),a)
        if name.startswith('dry_'):r((3,5,12,6),INK)
    elif name in ('carbon_iron_charge','carbon_dust_charge','carbon_crushed_charge','dry_lithium_charge','dry_zinc_charge','iridium_charge'):
        metal((3,8,12,13),'#484956')
        r((2,7,13,9),INK)
        for x,y in [(3,5),(9,4),(6,2),(6,6)]:
            P([(x,y+1),(x+2,y-1),(x+4,y+1),(x+3,y+3),(x+1,y+3)],a,INK)
            L((x+1,y+1,x+2,y),light)
        L((3,9,12,9),BRASS)
    elif name in ('washed_fiber','pitch_fiber'):
        for y in (3,6,9):
            L((2,y+1,7,y+3,13,y),INK,width=4)
            L((2,y+1,7,y+3,13,y),'#fbf0c7' if name=='washed_fiber' else '#664938',width=2)
        metal((6,5,8,11),BRASS)
    elif name in ('drive_battery','manganese_cell','gas_injector','displacement_agent','drilling_mud'):
        metal((6,1,9,3),BRASS);metal((4,3,11,13),'#45586a');r((5,6,10,10),a)
        if name=='drive_battery':P([(8,4),(5,8),(8,8),(7,12),(11,7),(8,7)],'#f4d460')
    elif name in ('bearing','seal','magnet','insulator','hydraulic_cylinder','diesel_engine','chassis','steel_mold','filter_mesh','carbon_electrode'):
        if name in ('bearing','seal','magnet','insulator'):
            E((1,1,14,14),a,outline=INK,width=2);E((4,4,11,11),tint(a,-44),outline=INK);E((5,5,10,10),(0,0,0,0))
            d.arc((2,2,13,13),180,268,fill=light)
        elif name in ('carbon_electrode','hydraulic_cylinder'):
            L((2,13,13,2),fill=INK,width=4);L((2,13,13,2),fill=STEEL,width=2);L((4,11,10,5),fill=INK,width=6);L((4,11,10,5),fill=a,width=4)
        else:
            metal((2,4,13,12),STEEL);metal((4,5,11,10),INK)
            for x in range(5,12,2):L((x,5,x,10),a)
            if name=='filter_mesh':
                for y in range(6,11,2):L((4,y,11,y),LIGHT)
            else:metal((3,2,6,3),BRASS);metal((9,2,11,3))
    elif kind in ('catalyst','spent'):
        metal((2,3,13,12),'#6d8286')
        for x in (4,8,11):
            for y in (5,9):
                E((x-1,y-1,x+1,y+1),a if kind=='catalyst' else '#5d514c',outline=INK)
        if kind=='spent':L((2,12,13,3),fill='#cc6a51',width=2)
        elif name.startswith('advanced'):L((3,3,12,3),fill=BRASS)
    elif name.endswith(('_ingot','_steel','_alloy','_brick')) or name in ('soap','synthetic_wax'):
        P([(1,9),(6,4),(13,4),(15,9),(10,13),(2,13)],dark,INK)
        P([(2,8),(7,4),(13,4),(9,8)],light);P([(2,9),(9,9),(9,12),(3,12)],a)
        L((10,9,13,6),tint(a,22));L((5,6,7,4),LIGHT)
    elif name.endswith(('_plate','_sheet','_film','_fabric','_prepreg')) or name in ('lining','visor','woven_fiber'):
        P([(1,6),(7,2),(14,5),(14,9),(7,14),(1,11)],dark,INK)
        P([(1,6),(7,2),(14,5),(7,11)],a,INK)
        L((3,6,7,3,12,5),fill=light);L((3,10,7,12,13,8),fill=tint(a,-6))
    elif 'fertilizer' in name or name in ('starch','glucose','cellulose'):
        P([(4,1),(11,1),(10,4),(14,10),(13,14),(2,14),(1,10),(5,4)],a,INK)
        r((3,4,11,5),INK);r((4,8,11,11),'#f6ead3');L((6,10,9,8),SEA,width=2);L((2,12,12,12),dark)
    elif name in ('polyethylene','polypropylene','polyester','rubber_compound','acrylic','phenolic','urea_resin','elastomer','polystyrene','polybutadiene'):
        for x,y in [(7,3),(4,7),(10,7),(7,11)]:
            E((x-3,y-2,x+3,y+2),a,outline=INK);r((x-1,y-1,x+1,y-1),light);r((x,y+1,x+1,y+1),dark)
    elif name.endswith(('crystal','chloride','sulfate','carbonate','alum','nitrate','fluorspar')):
        for x,y in [(5,5),(11,6),(8,2)]:
            h=rng.randint(6,8)
            P([(x-3,y+1),(x,y-1),(x+2,y+2),(x+2,y+h),(x-2,y+h+1)],a,INK)
            L((x-2,y+2,x,y,x,y+h),light);L((x+1,y+2,x+1,y+h-1),dark)
    else:
        P([(0,12),(2,9),(4,8),(6,5),(9,4),(11,8),(14,10),(15,12),(12,14),(4,14)],a,INK)
        for _ in range(45):
            x=rng.randrange(2,14);y=rng.randint(6+abs(x-8)//2,13)
            d.point((x,y),tint(a,rng.randrange(-33,29)))
        L((2,10,5,8,7,6,9,5),fill=light);L((4,13,12,13,13,11),dark)
        d.point((2,5),a);d.point((13,6),light)
    return im

def armor(root):
    for name,a in [('engineering',SEA),('quantum_engineering',BRASS)]:
        for layer in (1,2):
            im=Image.new('RGBA',(64,32))
            d=ImageDraw.Draw(im)
            for x,y,w,h in [(0,8,32,8),(8,0,16,8),(0,20,16,12),(4,16,8,4),(16,20,24,12),(20,16,16,4),(40,20,16,12),(44,16,8,4)]:
                bevel(d,(x,y,x+w-1,y+h-1),'#354855')
                for t in range(x,x+w-3,4):
                    bevel(d,(t,y+1,t+3,y+h-3),'#68818a',21)
                d.line((x,y+h-2,x+w-1,y+h-2),a)
            d.rectangle((7,9,16,13),INK);d.rectangle((8,10,15,12),'#37a9b0')
            d.line((9,10,14,10),fill='#d1ffff')
            d.line((0,8,31,8),fill=a)
            for x in (2,10,22,35,42,50):
                d.rectangle((x,22,x+1,24),a)
            d.rectangle((23,21,24,28),INK);d.rectangle((22,23,25,24),'#7bf8ef')
            save(im,root,'models/armor/'+name+'_layer_'+str(layer))
            save(im,root,('entity/equipment/humanoid/' if layer==1 else 'entity/equipment/humanoid_leggings/')+name)
def artwork(root,entries):
    armor(root)
    emitted = set()
    for e in entries:
        k=e['id'];kind=e['kind']
        if k=='pumpjack':
            pump_art(root)
        elif kind=='machine' or k in COMPONENTS:
            machine_art(root, k, emitted)
        elif kind in ('block','ore'):
            save(rock(k),root,'block/'+k)
        elif kind=='fluid':
            for suffix in ('bucket','cell'):save(sprite(k+'_'+suffix,suffix,0),root,'item/'+k+'_'+suffix)
        else:save(sprite(k,kind,0),root,'item/'+k)
    for k in ('fluid_flow','fluid_still'):
        im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im);rng=Random(k)
        noise(d,(0,0,15,15),'#e2e2e2',rng,8)
        for _ in range(12):
            x,y=rng.randrange(16),rng.randrange(16)
            d.line((x,y,x+(2 if k=='fluid_flow' else 5),y+1),fill='#f4f4f4')
        save(im,root,'block/'+k)

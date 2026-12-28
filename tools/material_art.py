"""Draw Chemiera materials on the indexed templates from the selected Machinera JAR."""
from io import BytesIO
import json
from math import cos, sin, tau
from zipfile import ZipFile

from PIL import Image

from art import save


# Machinera tin, steel and bronze share these seven steps from outline to specular edge.
INGOTS = {
    'aluminium_ingot': '26343c 546976 89a2ad b9d1d8 d7e7e9 eef6f7 ffffff',
    'gallium_ingot':   '242a47 475881 788bc1 a1b5e0 c4d4f3 e3edff ffffff',
    'titanium_ingot':  '1b293b 324766 526d8d 7d99b5 99b5c9 b7d4e5 e7faff',
    'zinc_ingot':      '253338 455e66 678892 91adb5 b0c9d2 cde2ea efffff',
    'nickel_ingot':    '23332e 425f53 6c8a74 91b49b b8ceb0 d7e7c6 fbffe3',
    'manganese_ingot': '201d33 403855 605a7a 827d9b a19bb6 c7c0d5 f1ecfa',
    'manganese_steel': '141727 2a2d49 424668 606586 8389a9 a8b0cd d3ddf3',
    'vanadium_steel':  '14242a 253f48 395c68 557d87 7299a1 98bcc1 d0eeeb',
    'platinum_ingot':  '35303a 716471 a1929c c7b6bd e6d8d3 f8ede3 fffffa',
    'palladium_ingot': '34312c 625d54 8d887c b6af9c d6cfb7 eee8d0 fffdec',
    'rare_earth_alloy':'1b3328 315b48 528766 76b285 9bd2a1 c5eac0 efffda',
}

# Source item, still and flowing frame durations (ticks). These are visual families only.
SURFACES = {
    'fluid': ('distilled_water', 2, 1),
    'oil': ('creosote', 3, 2),
    'slurry': ('fertilizer_slurry', 3, 2),
    'gas': ('hydrogen', 2, 1),
}


def texel(style, u, v, phase, flowing):
    """Periodic in both tile axes and in time, including the last-to-first transition."""
    if flowing:
        v += phase if style == 'gas' else -phase
        # Advect a continuous pattern. Keep the leading highlights moving with the current.
        phase = 0
    if style == 'gas':
        # Rising curls become translucent between plumes.
        u += 0.55 * sin(v + phase) + 0.24 * cos(2 * v - phase)
        mist = sin(2 * u + v + phase) + 0.65 * cos(u - 2 * v - phase) + 0.35 * sin(4 * u + v)
        return 216 + round(19 * mist), 196 + round(27 * mist)
    if style == 'oil':
        # Long, narrow reflections over a darker, slowly moving surface.
        if flowing:
            band = 2 * u + 1.15 * sin(v) + 0.55 * sin(2 * v + u)
            phase = v
        else:
            band = 2 * v + 1.25 * sin(u + phase) + 0.55 * sin(2 * u - phase + v)
        shine = max(0, cos(band)) ** 6
        return round(178 + 21 * sin(band + phase) + 56 * shine), 255
    if style == 'slurry':
        # Fine suspended grains move with the mottled carrier.
        u += 0.22 * sin(v + phase)
        v += 0.18 * cos(2 * u - phase)
        grain = sin(5 * u + 3 * v) * cos(2 * u - 4 * v)
        base = 201 + 13 * sin(2 * u + v + phase) + 9 * cos(3 * v - phase)
        return round(base + (32 if grain > 0.75 else -42 if grain < -0.68 else 12 * grain)), 255
    # Crossing ripples with broken crests. Stretch them along the current.
    wave = sin(2 * u + sin(v + phase) + phase) + cos(u - (1 if flowing else 2) * v - phase)
    ripple = sin(3 * u + 2 * v + cos(u + phase)) * cos(3 * v - phase)
    return round(211 + 12 * wave + 9 * ripple + 32 * max(0, 1 - abs(wave + 0.4 * ripple) * 3)), 248


def animation(root, style, flowing, ticks):
    size = 32 if flowing else 16
    sheet = Image.new('RGBA', (size, size * 32))
    for frame in range(32):
        for y in range(16):
            for x in range(16):
                val, a = texel(style, tau * x / 16, tau * y / 16, tau * frame / 32, flowing)
                sheet.putpixel((x, y + frame * size), (val, val, val, a))
        if flowing:
            # Rotated flow UVs sample the centre of a double-width tile.
            top = frame * size
            tile = sheet.crop((0, top, 16, top + 16))
            for x, y in ((16, 0), (0, 16), (16, 16)):
                sheet.paste(tile, (x, top + y))
    name = 'block/' + style + ('_flow' if flowing else '_still')
    save(sheet, root, name)
    meta = {'animation': {'frametime': ticks, 'interpolate': ticks > 1}}
    (root / (name + '.png.mcmeta')).write_text(json.dumps(meta) + '\n', encoding='utf8')
    return sheet


def indexed(host, texture, window=None):
    """Read the host's pixel positions and luminance ranks, discarding its material colors."""
    path = 'assets/mhera/textures/' + texture.removeprefix('mhera:') + '.png'
    with Image.open(BytesIO(host.read(path))) as source:
        image = source.convert('RGBA')
    if image.size != (16, 16):
        raise ValueError('Unexpected Machinera template size: ' + path)
    if window:
        image = image.crop(window)
    colors = sorted({c for c in image.getdata() if c[3]}, key=lambda c: sum(c[:3]))
    indices = {c: i for i, c in enumerate(colors)}
    pixels = [(i % image.width, i // image.width, indices[c])
              for i, c in enumerate(image.getdata()) if c[3]]

    def paint(palette):
        if len(palette) != len(colors):
            raise ValueError('Unexpected Machinera palette: ' + path)
        result = Image.new('RGBA', (16, 16))
        dx, dy = window[:2] if window else (0, 0)
        for x, y, i in pixels:
            result.putpixel((x + dx, y + dy), palette[i])
        return result

    return paint


def bucket_palette(sheet):
    # As in Machinera's generate_bucket_contents.py, sample the whole still animation.
    # The grayscale sheet lets every tint share the same luminance percentiles.
    levels = sorted(sheet.getchannel('R').getdata())
    return [levels[round((len(levels) - 1) * p)] / 255 for p in (0.08, 0.50, 0.95)]


def palette(rgb, shades, gas=False):
    return [tuple(round(c * scale + (255 - c * scale) * white) for c in rgb)
            + (alpha if gas else 255,) for scale, white, alpha in shades]


def generate(root, entries, swatches, host_file):
    """Write material sprites and return the two-layer container models."""
    fluids = {r['id'] for r in entries if r['kind'] == 'fluid'}
    colors = {r['id']: r for r in swatches}
    if fluids != colors.keys() or len(colors) != len(swatches):
        raise ValueError(f'Fluid palette mismatch or duplicate: {fluids ^ colors.keys()}')
    styles = {r['texture'] for r in swatches}
    if styles != SURFACES.keys():
        raise ValueError(f'Unexpected fluid textures: {styles ^ SURFACES.keys()}')
    models = {}
    with ZipFile(host_file) as host:
        def model(key):
            return json.loads(host.read('assets/mhera/models/item/' + key + '.json'))

        ingot = indexed(host, model('tin_ingot')['textures']['layer0'])
        for name, ramp in INGOTS.items():
            save(ingot([tuple(bytes.fromhex(c)) + (255,) for c in ramp.split()]), root, 'item/' + name)

        shell = model('fluid_cell')['textures']['layer0']
        for style, (source, still_ticks, flow_ticks) in SURFACES.items():
            still = animation(root, style, False, still_ticks)
            animation(root, style, True, flow_ticks)
            low, body, high = bucket_palette(still)
            bucket = model(source + '_bucket')
            mouth = indexed(host, bucket['textures']['layer1'])
            window = indexed(host, model(source + '_cell')['textures']['layer0'], (6, 3, 10, 13))
            gas = style == 'gas'
            surface = [(low * .89, 0, 100), (body, 0, 134), (high, .10, 164), (high, .30, 194)]
            if style != 'fluid':
                surface.insert(0, (low * .70, 0, 67))
            glass = [(.62, 0, 145), (.96, 0, 195), (1, .25, 220), (1, .63, 245)]
            for name, row in colors.items():
                if row['texture'] != style:
                    continue
                rgb = bytes.fromhex(row['rgb'])
                if len(rgb) != 3:
                    raise ValueError('Invalid fluid tint: ' + name)
                for suffix, template, shades, base in (
                        ('bucket', mouth, surface, bucket['textures']['layer0']),
                        ('cell', window, glass, shell)):
                    item = name + '_' + suffix
                    save(template(palette(rgb, shades, gas)), root, 'item/' + item)
                    models[item] = {'parent': 'minecraft:item/generated',
                                    'textures': {'layer0': base, 'layer1': 'chera:item/' + item}}
                    if gas and suffix == 'bucket':
                        models[item]['display'] = bucket['display']
    return models

"""Rebuild Chemiera's original machinery material atlas and bilingual operator prompts."""
from pathlib import Path
import json
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
SWATCH = (
    '#E89B21', '#35424D', '#23292E', '#377687',
    '#869BA4', '#EDAD21', '#FFF6C2', '#F38021',
    '#29CBBC', '#33424D', '#FFCE41', '#C94932',
    '#C8D5DB', '#768A91', '#24868A', '#455461',
)


def pixel(x, y):
    band = y // 64
    y %= 64
    tone = SWATCH[band]
    h = ((x * 281 + y * 6997) ^ (x * y * 37 + (y << 8))) & 255
    delta = h % 9 - 4
    if band in (0, 1, 4, 14):
        delta += (7 if y % 16 == 0 else -16 if y % 16 == 15 else 0)
        if x % 24 in (1, 22) and y % 16 in (2, 13):
            delta -= 24
        if h > 251 and band in (0, 14):
            tone = '#887256'
    elif band == 2:
        delta += (10 if (x + 2 * abs(4 - y % 8)) % 6 < 2 else -3)
    elif band == 3:
        delta += (20 if (x + y // 2) % 20 in (1, 2, 5) else 0) + (y % 10)
    elif band == 5:
        tone = '#FFCC3D' if (x + y) % 9 < 5 else '#262F34'
    elif band in (6, 7, 8, 10, 11):
        delta += 12 if y % 4 <= 1 else -14
    elif band == 9:
        delta += -29 if y % 3 else 30
        if x % 10 == 0:
            delta += 20
    elif band == 12:
        delta += 18 if x % 5 < 2 else -18
    elif band == 13:
        delta += (x % 27 == 0) * -8 + (h > 249) * 15
    elif band == 15:
        delta += 13 if (x ^ y) % 4 == 1 else -12
    return bytes(max(0, min(255, v + delta)) for v in bytes.fromhex(tone[1:]))


def chunk(code, data):
    return struct.pack('>I', len(data)) + code + data + struct.pack('>I', zlib.crc32(code + data))


def atlas():
    rows = b''.join(bytes([0]) + b''.join(pixel(x, y) for x in range(256)) for y in range(1024))
    data = bytes.fromhex('89504e470d0a1a0a')
    data += chunk(b'IHDR', struct.pack('>2I5B', 256, 1024, 8, 2, 0, 0, 0))
    data += chunk(b'IDAT', zlib.compress(rows, 9)) + chunk(b'IEND', b'')
    output = ROOT / 'src/common/src/main/resources/assets/chera/textures/entity/earthworks.png'
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(data)


def translations():
    names = {
        'tunnel_borer': ('盾构机', 'Tunnel Boring Machine', '掘进', 'Bore', '掘进与衬砌', 'Line tunnel'),
        'bulldozer': ('推土机', 'Bulldozer', '削土', 'Cut', '推填', 'Grade'),
        'excavator': ('挖掘机', 'Excavator', '挖取', 'Dig', '卸料', 'Dump'),
        'road_roller': ('压路机', 'Road Roller', '铺沥青', 'Pave', '碾压土路', 'Compact'),
    }
    controls = {
        'work': ('作业（按住）', 'Operate (hold)'),
        'assist': ('开关作业辅助', 'Toggle assistance'),
        'raise': ('升铲或伸臂', 'Raise blade or extend arm'),
        'lower': ('降铲或收臂', 'Lower blade or retract arm'),
        'mode': ('切换工作部件模式', 'Switch attachment mode'),
        'hold': ('打开车载货仓', 'Open cargo hold'),
    }
    text = {
        'controls': ('按住 %s 作业 · %s 辅助 · %s 切换模式 · %s 货仓 · 潜行离座', 'Hold %s to work · %s assist · %s mode · %s cargo · Sneak to exit'),
        'assist': ('辅助', 'Assist'),
        'manual': ('手动', 'Manual'),
        'unload': ('收车前请先清空货仓', 'Empty the hold before recovering the vehicle.'),
        'charged': ('电池组剩余 %s FE', 'Battery %s FE'),
        'fueled': ('油箱剩余 %s mB', 'Tank %s mB'),
        'cannot_fill': ('请检查剩余空间，油箱不能混装燃料', 'Check tank space and fuel type. Mixing is disabled.'),
        'recover': ('请用空桶回收整桶余油，零头用空通用流体单元回收', 'Use empty buckets for full liters, then an empty Universal Fluid Cell.'),
        'wrong_cell': ('请检查油箱和流体单元的燃料种类与容量', 'Check the tank, cell type and volume.'),
        'already_electric': ('已安装纯电动力', 'Electric drive already fitted.'),
        'converted': ('已改装纯电动力，将可放电电池放入货仓即可充电', 'Electric drive fitted. Place a charged battery in the hold.'),
        'gauges': ('%s  ·  货仓 %s/27  ·  %s  ·  %s  ·  %s', '%s  ·  Cargo %s/27  ·  %s  ·  %s  ·  %s'),
        'space': ('请在四周无障碍的空地上放置工程机械', 'Clear space to deploy the vehicle.'),
        'deployed': ('右击加油或乘坐，潜行右击打开货仓', 'Use to fuel or board. Sneak and use to open the hold.'),
        'fault.empty': ('动力不足，补给后松开按键再试', 'Out of power. Refill and release controls.'),
        'fault.disabled': ('当前规则停用了该车辆或动力方式', 'This vehicle or power source is disabled by the current rules.'),
        'fault.protected': ('已停机。前方是受保护区域或设备', 'Stopped at protected terrain or a machine.'),
        'fault.blocked': ('已停机。前方有障碍物', 'Obstruction ahead. Release controls.'),
        'fault.fluid': ('施工面有流体，请先排空', 'Drain the work face first.'),
        'fault.grade': ('路基不平或超出作业高度，请先整平', 'Uneven bed or grade out of range. Level the ground first.'),
        'fault.unloaded': ('前方区块尚未加载，作业暂停', 'Waiting for the next chunk to load.'),
        'fault.full': ('货仓已满，请先卸料', 'Cargo hold full. Unload before proceeding.'),
        'fault.fill': ('请在货仓放入泥土、砂砾、沙子或圆石供回填', 'Load dirt, gravel, sand or cobblestone for fill.'),
        'fault.mix': ('缺少沥青混合料', 'Load Asphalt Mix.'),
        'fault.lining': ('缺少盾构管片', 'Load Tunnel Lining Segments.'),
        'fault.cargo': ('货仓里没有可卸下的方块', 'No blocks to unload.'),
    }
    for column, locale in enumerate(('zh_cn', 'en_us')):
        values = {'entity.chera.' + name: row[column] for name, row in names.items()}
        values['key.categories.chera.driving'] = ('化工纪元 · 工程机械', 'Chemiera · Earthworks')[column]
        values['key.category.chera.driving'] = values['key.categories.chera.driving']
        for name, row in names.items():
            for mode in range(2):
                values[f'vehicle.chera.mode.{name}.{mode}'] = row[column + 2 + mode * 2]
        values.update({'key.chera.vehicle.' + k: v[column] for k, v in controls.items()})
        values.update({'vehicle.chera.' + k: v[column] for k, v in text.items()})
        (ROOT / 'spec' / f'vehicle_{locale}.json').write_text(
            json.dumps(values, ensure_ascii=False, sort_keys=True, indent=2) + chr(10), encoding='utf-8')


if __name__ == '__main__':
    atlas()
    translations()

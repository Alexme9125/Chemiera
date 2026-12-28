"""Production dispatch, metered utilities and optional gas conditioning."""


def materials(register):
    register("machine", """
workshop_controller 车间控制器 Workshop Controller
power_cabinet 智能配电柜 Smart Switchboard
metering_valve 电动计量阀 Motorized Metering Valve
field_meter 现场综合仪表 Field Meter
service_station 公共水电站 Public Utility Station
""")
    register("block", """
signal_wire 工业信号线 Industrial Signal Cable
wireless_terminal 无线通信终端 Radio Terminal
""")
    register("item", """
dispatch_card 调度卡 Dispatch Card
""")


def recipes():
    from model import crafts, add
    crafts("""
signal_wire signal_wire:12 RCR/WWW/RCR m.rubber conductive_paste m.insulated_copper_cable
dispatch_card dispatch_card _S_/CBC/_R_ sensor conductive_paste transistor_board m.rubber
field_meter field_meter GSG/CBC/AAA v.glass sensor m.insulated_copper_cable transistor_board aluminium_plate
metering_valve metering_valve SBS/TPT/ARA seal transistor_board m.iron_tank m.pump aluminium_plate sensor
power_cabinet power_cabinet CSC/BMB/III m.coil sensor transistor_board m.machine m.iron_plate
service_station service_station PSP/TMT/VCV m.pump field_meter m.steel_tank m.advanced_machine metering_valve transistor_board
workshop_controller workshop_controller SCL/AMA/DPD signal_chip dispatch_card logic_chip composite_plate m.advanced_machine memory_chip integrated_board
wireless_terminal wireless_terminal _A_/MSM/CBC v.iron_bars magnet signal_chip m.coil integrated_board
""")
    # Keep the quick route first. Unprogrammed stills use the first matching recipe.
    add("coal", """
water_gas_quick still 120 96 00 - - e.water_gas:1000 - syngas:600 | | 水煤气经快速净化和配比调整后得到合成气。每桶用时 120 刻，损失 400 mB。
water_gas_recovery still 200 96 00 - - e.water_gas:1000 - syngas:800 | | 延长分离时间，回收更多合成气。每桶用时 200 刻，损失 200 mB。出口不足 800 mB 时等待腾空。
""")


TITLES = {
    "water_gas_quick": ("水煤气快速调质", "Rapid water gas conditioning"),
    "water_gas_recovery": ("水煤气高回收率调质", "High-recovery water gas conditioning"),
}

NOTES = {
    "water_gas_quick": "Quick purification and blending yield 600 mB of synthesis gas from a bucket of water gas in 120 ticks.",
    "water_gas_recovery": "Longer separation recovers 800 mB per bucket in 200 ticks. The still waits for 800 mB of free outlet capacity.",
}

WIKI = {
    "dispatch_card": (
        "单独手持一张卡，先右击车间控制器，再右击已手选配方的机器，将该工艺加入许可单。重复操作可移除。用空白卡右击受控机器可解除接管。先点需货方控制器，再点供货方控制器，可建立或取消供货关系。再次点击同一控制器可清空卡片。",
        "Hold a single card. Use it on the workshop controller, then on a machine with a manually selected recipe to toggle permission. Use a blank card on a managed machine to release it. Select the receiving controller then the supplier to toggle a supply link. Select the same controller twice to clear the card."),
    "workshop_controller": (
        "每台控制器管理一台生产设备。用信号线连接设备，给仪表、阀门和配电柜分别刷调度卡。登记首条工艺后、向下游供货前，点击左侧产品名可切换保底产物。例如过滤草木灰浸出浆时，可把浸取炭渣切换为碳酸钾浸出液。添加的工艺都必须能产出所选产品。按交期、耗材或耗电下单，批次之间才能换产。货物确实丢失时可手动清除在途记录。",
        "One controller schedules one machine. Wire and bind meters, valves and switchboards with a card. Register the first recipe, then click the product name on the left before linking a customer. Choose any guaranteed output, such as the liquor from ash filtration. Every approved recipe must supply that output. Optimize whole batches for time, materials or energy. Clear transit only for lost shipments."),
    "signal_wire": (
        "把控制器、加工设备与现场仪表接到同一段连续的信号线上。控制器最多巡检 128 段线，不会主动加载区块。断线后设备完成在制品再等待，配电柜恢复本地顺序。",
        "Connect the controller, machine and instruments with a continuous line of up to 128 cable blocks. The controller never loads chunks. A disconnected machine finishes its current batch, then waits. Switchboards revert to local priority."),
    "wireless_terminal": (
        "需货和供货两端各接一台通信终端，使用调度卡指定上游。终端只传订单，货物仍通过管线或运输设备交付。远处车间须保持加载。各厂自行供电并选择允许的工艺。",
        "Wire one terminal to each controller and link the receiver to its supplier with a dispatch card. Radio carries orders only. Use physical logistics to deliver goods. Keep distant workshops loaded. Each workshop controls its own power and recipes."),
    "field_meter": (
        "选择相邻方向，读取设备电量、储液量或流量。接入本地控制器后，可用下限保护库存。低于设定值时暂缓下一批，恢复后自动启动。流量按相邻计量阀的实际读数统计。",
        "Choose a neighboring side to monitor energy, liquid level or flow. A wired controller holds new batches below the selected minimum and resumes once it is met. Flow reads the adjacent metering valve's actual throughput."),
    "metering_valve": (
        "独立使用时按设定流量泵送液体，红石信号可关阀。贴在受控机器旁并接入信号线，出口接回流管。阀门只送本批缺少的液体。换产时，已供液的阀门和机器会退回下一批用不到的余液，等出口清空再开工。待用的其他阀门保留库存。",
        "A standalone valve pumps liquid at the set rate. Redstone closes it. Wire a valve beside the managed machine and connect its outlet to a return tank. The valve delivers only the missing dose. When changing recipes, the machine and active valves return obsolete fluids before the next batch. Idle valves keep their stock."),
    "power_cabinet": (
        "上下两面接入电源，东西南北四面各接一条支路。逐路设定优先级和功率上限，总输出上限为 4,096 FE/t。接入信号线后，控制器可按储电量、订单和公共负荷切换优先支路。各路上限始终有效。",
        "Supply power from above or below. Connect four horizontal branches and set each priority and cap. Total output is limited to 4,096 FE/t. A wired controller can prioritize a branch based on stored energy, production orders or public demand. Caps always apply."),
    "service_station": (
        "输入电力和水，选择工业、灌溉或公共服务。工业供水能加快相邻化工设备，灌溉能促进附近作物生长。与经贸纪元合作枢纽相邻时，合同按实际交付的水电结算。每刻最多交付 512 FE 和 20 mB，库存不足时基础服务不受影响。",
        "Supply power and water. Industrial service speeds adjacent chemical machines and irrigation helps nearby crops. Place the station beside a Monetera cooperation hub to deliver contracted utilities. Only accepted supplies are billed, up to 512 FE and 20 mB per tick. Basic services remain available during shortages."),
}

GUI = {}

def _text(key, zh, en):
    GUI["gui.chera.dispatch." + key] = zh, en


for _key, _zh, _en in (
    ("manual", "电子工作台须手焊，请改用自动焊接机或智能装配机", "Solder this bench manually. Automate a soldering machine or smart assembler."),
    ("managed", "等待车间指令", "Awaiting orders"),
    ("permissions", "点击查看下一条许可工艺。在机器上选定配方，再刷一次调度卡即可移除", "Click to cycle allowed recipes. Select one on the machine and bind again to remove it."),
    ("products", "空闲且未绑定客户时点击，切换所有许可工艺都能稳定产出的产品", "While idle with no customer, click to cycle guaranteed products common to all approved recipes."),
    ("single", "请单独手持一张调度卡", "Hold a single dispatch card"),
    ("first", "已记录控制器。右击设备登记工艺，或右击供货方控制器", "Controller selected. Use the card on a machine or a supplier."),
    ("use_controller", "先用调度卡右击本地控制器", "Select the local controller first."),
    ("busy", "本批结束后再调整供货关系", "Wait for this batch to finish."),
    ("released", "设备已恢复独立运行", "The machine is now independent."),
    ("invalid", "控制器不可用。请检查区块和调度卡，再重新选择", "Controller unavailable. Check that both sites are loaded and reselect."),
    ("cleared", "已清空调度卡", "Card cleared."),
    ("occupied", "已绑定其他设备或同种物料已有供货方", "Another binding or a supplier for this product already exists."),
    ("field", "现场设备已登记，请接通信号线", "Device registered. Connect its signal cable."),
    ("choose", "请先在机器上手选配方", "Choose a machine recipe first."),
    ("reset_hint", "最后一条工艺需在控制器暂停后解除", "Pause the controller and reset it to remove the last recipe."),
    ("removed", "已移除这条工艺许可", "Recipe permission removed."),
    ("limit", "每台控制器最多登记八种工艺和八家供货方", "A controller supports up to eight recipes and eight suppliers."),
    ("wrong_product", "所选工艺不供应指定产品，或下游用不到这种原料", "No guaranteed matching product or downstream ingredient."),
    ("registered", "已允许这条工艺，接通信号线后即可下单", "Recipe authorized. Connect signal cable and place an order."),
    ("unlinked", "已解除供货关系", "Supply link removed."),
    ("cycle", "供货路径循环、过长或上游未加载", "Cyclic, too long or unloaded supply route."),
    ("linked", "已指定供货方。两厂都要接入通信终端，原料走实物运输", "Supplier assigned. Wire radio terminals at both sites and transport goods physically."),
    ("queue", "本次订购 %s    尚需生产 %s", "Order %s    Still required %s"),
    ("routing", "许可工艺 %s    供货方 %s    无线%s", "Recipes %s    Suppliers %s    Radio %s"),
    ("online", "在线", "online"),
    ("offline", "离线", "offline"),
    ("clear_way", "清除在途", "Clear transit"),
    ("reset", "解除绑定", "Reset links"),
    ("cancel", "撤销余单", "Cancel rest"),
    ("submit", "下单 · 先扣可用库存", "Order after deducting stock"),
    ("controller_help", "先用调度卡选控制器，再选机器上的工艺或上游控制器", "Use a card on this controller, then a programmed machine or supplier."),
    ("paused_help", "货物丢失才清除在途。解除绑定会清空工艺和订单", "Clear transit only for lost cargo. Resetting also clears recipes and orders."),
    ("next", "下批 %s    计划剩余 %s 批", "Next %s    Planned batches %s"),
    ("supply", "上刻输出 %s / 4096 FE", "Last tick %s / 4096 FE"),
    ("local", "按本地顺序配电", "Local priority"),
    ("override", "控制器优先保障%s侧", "Controller prioritizes %s"),
    ("branch", "%s侧支路", "%s branch"),
    ("rank", "优先级 %s", "Priority %s"),
    ("priority", "优先%s侧", "Favor %s"),
    ("meter_reading", "储量或流量占比 %s", "Measured level or flow %s"),
    ("minimum", "下限 %s", "Minimum %s"),
    ("throughput", "上秒实际流量", "Flow last second"),
    ("reserve", "留用 %s mB", "Keep %s mB"),
    ("release", "退到出口", "Drain to outlet"),
    ("power_cabinet_hint", "顶底受电，水平支路送电。优先级 1 最高", "Vertical input, horizontal output. Priority 1 is highest."),
    ("power_cabinet_help", "先选支路，再设置优先级和上限。自动规则需调度卡和信号线", "Select a branch, rank and cap. Automation needs a card and cable."),
    ("field_meter_hint", "选择仪表读取的相邻方向", "Select an adjacent side to monitor."),
    ("field_meter_help", "接入控制器后，读数低于下限时不再开新批次", "A linked controller pauses new batches below the minimum."),
    ("metering_valve_hint", "左进液，右回流。红石信号关阀", "Inlet left, return right. Redstone closes the valve."),
    ("metering_valve_help", "贴在工艺设备旁，用调度卡登记，出口接回流管", "Place against the machine, bind by card and pipe the outlet back."),
    ("service_station_hint", "左侧供水。工业用水加快相邻机器运转", "Supply water on the left to speed adjacent machines."),
    ("service_station_help", "贴着合作枢纽交付水电。灌溉服务覆盖同层 9×9 区域", "Supply adjacent hubs. Irrigation covers a 9×9 area at station height."),
    ("batches", "批次", "Lots"),
    ("due", "待产", "Due"),
    ("sources", "上游", "Sources"),
    ("en_route", "待收", "Ordered"),
    ("state", "状态", "State"),
):
    _text(_key, _zh, _en)

for _kind, _labels in {
    "state": [
        ("就绪", "Ready"), ("等待接入", "No target"), ("信号中断", "Signal lost"),
        ("供电不足", "Low power"), ("库存保护", "On hold"), ("等待余液回流", "Drain return"),
        ("等待设备或原料", "Awaiting inputs"), ("生产中", "Running"), ("出口已满", "Output full"),
        ("等待上游", "Supplier unavailable"), ("检查许可或升级", "Check permits or upgrades"),
        ("已暂停", "Paused"), ("等待洁净室净化", "Waiting for clean air"),
    ],
    "policy": [("交期优先", "Fastest"), ("节省原料", "Save inputs"), ("节省电力", "Save power")],
    "side": [("北", "North"), ("东", "East"), ("南", "South"), ("西", "West"), ("上", "Up"), ("下", "Down")],
    "switch": [
        ("本地顺序", "Manual priority"), ("有生产订单时", "Production demand"),
        ("电量或库存偏低时", "Low charge or stock"), ("公共设施有负荷时", "Utility demand"),
    ],
    "meter": [("电量", "Charge"), ("液位", "Fluid level"), ("流量", "Flow")],
    "service": [("综合服务", "Combined"), ("工业供水", "Industry"), ("农业灌溉", "Irrigation"), ("公共合同", "Contracts")],
}.items():
    for _index, (_zh, _en) in enumerate(_labels):
        _text(f"{_kind}_{_index}", _zh, _en)

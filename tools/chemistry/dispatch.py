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
water_gas_quick still 120 96 00 - - e.water_gas:1000 - syngas:600 | | 将环保纪元的水煤气送入减压蒸馏器做快速净化和配比调整，每 1,000 mB 水煤气在 120 刻内产出 600 mB 合成气，损失 400 mB。
water_gas_recovery still 200 96 00 - - e.water_gas:1000 - syngas:800 | | 延长减压蒸馏器的分离时间至 200 刻，每 1,000 mB 环保纪元水煤气可回收 800 mB 合成气，仅损失 200 mB。输出罐空余不足 800 mB 时会等待腾空。
""")


TITLES = {
    "water_gas_quick": ("水煤气快速调质", "Rapid water gas conditioning"),
    "water_gas_recovery": ("水煤气高回收率调质", "High-recovery water gas conditioning"),
}

NOTES = {
    "water_gas_quick": "Condition 1,000 mB of Ecolera water gas in a vacuum still to obtain 600 mB of synthesis gas in 120 ticks, losing 400 mB.",
    "water_gas_recovery": "Extend separation in the vacuum still to 200 ticks to recover 800 mB of synthesis gas per 1,000 mB of Ecolera water gas, losing only 200 mB. The still waits until 800 mB of outlet space is free.",
}

WIKI = {
    "dispatch_card": (
        "调度卡用于把车间控制器与本地生产设备、现场仪表以及上游供货控制器配对，操作时必须单独手持一张卡。先右击车间控制器记录主站，再右击已手动选好配方的生产设备即可将该工艺加入许可列表，再次对同一配方执行相同操作则移出列表；对现场综合仪表、电动计量阀、智能配电柜或公共水电站执行同样配对后，再接通工业信号线即可联动。建立跨车间供货关系时，先右击需货方控制器，再右击供货方控制器即可建立或解除联动。用空白调度卡右击空闲状态的受控设备可解除接管，连续两次右击同一控制器则清空卡片上的临时记录。卡片也可放入智能采矿机顶部的控制木桶用于切换开采目标。",
        "The dispatch card pairs a workshop controller with its local machine, field instruments and upstream supplier controllers, and must be held as a single item during setup. Use the card on a workshop controller first, then on a machine with a manually selected recipe to add that recipe to the approved list, or repeat on the same recipe to remove it. Use the same two-step pairing on field meters, metering valves, smart switchboards or public utility stations before wiring them with industrial signal cable. To create or remove a supply link, use the card on the receiving controller first and then on the supplier controller. Use a blank card on an idle managed machine or instrument to release it back to independent operation, or use the card on the same controller twice to clear it. A single card also works as the selector inside a smart miner's top control barrel."),
    "workshop_controller": (
        "车间控制器按订单自动调度一台生产设备，并协调本地的现场综合仪表、电动计量阀与智能配电柜，也可联动上游供货控制器。接通电源后（每 10 刻调度一次消耗 40 FE），用工业信号线将控制器与生产设备及现场装置连成一片，再用调度卡登记许可工艺与现场装置；每台控制器最多登记 8 条许可工艺、8 家上游供货方和 8 台现场综合仪表。登记首条工艺后，在空闲且尚未绑定下游客户前，点击界面左侧产物按钮可切换所有许可工艺共同稳定产出的保底目标，例如将草木灰浸出浆过滤的目标从浸取炭渣切为碳酸钾浸出液。下单时单笔最多 8,000 个物品或 8,000 mB 流体，系统先扣除设备出口已有现货，再按交期优先（耗时最短）、节省原料或节省电力三种策略规划整批排产，且只在批次之间换产。暂停控制器并等当前批次完成后，可使用清除在途（仅在货物确实丢失时清理）、撤销余单或解除绑定功能。",
        "The workshop controller schedules a single production machine by order and coordinates its paired field meters, motorized metering valves, smart switchboards and upstream suppliers. Power the controller (40 FE per 10-tick scheduling pulse), wire it to the machine and field devices with industrial signal cable and bind recipes and instruments with a dispatch card; each controller supports up to eight approved recipes, eight suppliers and eight field meters. After registering the first recipe, while idle and before linking a downstream customer, click the product button on the left to cycle among guaranteed outputs shared by all approved recipes, such as switching ash filtration from leached char to potash liquor. Orders support up to 8,000 items or 8,000 mB, deducting ready output stock first and planning whole batches by fastest time, lowest material cost or lowest energy cost, with recipe changes happening only between batches. Pausing the controller once the current batch finishes unlocks buttons to clear lost transit counts, cancel remaining demand or reset all bindings."),
    "signal_wire": (
        "工业信号线用于将车间控制器与受控生产设备、无线通信终端及各类现场配电和仪表装置连成同一本地控制网。控制器每 10 刻沿连续线缆巡检一次，最多延伸 128 格信号线，且不会主动加载未加载区块。断线或区块卸载后，正在加工的生产设备会先完成当前批次再停机等待，智能配电柜恢复本地支路优先级；若已绑定的现场综合仪表失联，控制器也会暂缓开启新批次。",
        "Industrial signal cable links a workshop controller to its production machine, radio terminal and local field instruments in one continuous network. Every 10 ticks the controller scans up to 128 connected cable blocks and never force-loads unloaded chunks. If the line breaks or a chunk unloads, a running machine finishes its current batch before waiting for new permits, smart switchboards revert to local branch priority and any disconnected bound field meter holds new batches until reconnected."),
    "wireless_terminal": (
        "无线通信终端用于在两个已配对的车间控制器之间传递补货订单。将需货方和供货方控制器各自通过工业信号线接上一台无线通信终端，再用调度卡先点需货方、再点供货方即可建立供货联动。终端只负责发送和追踪订单，不传送任何物品、流体或电力，原料仍须通过管道或物流设备实际运送。远端车间必须保持区块加载，且各车间各自供电并独立管理许可工艺。",
        "The radio terminal relays replenishment orders between paired workshop controllers. Wire one terminal onto each controller's industrial signal cable network, then link the receiving controller to the supplier controller with a dispatch card. Radio terminals carry orders only and never move items, fluids or power, so physical pipes or transport systems must deliver the goods. Both workshops must stay in loaded chunks, and each workshop manages its own power and approved recipes."),
    "field_meter": (
        "现场综合仪表读取相邻单侧设备的电量、液位或流量，并在接入车间控制器后提供库存下限保护。通电运行时每刻消耗 1 FE，可在界面选择六个相邻方向之一，并在电量（FE）、液位（mB）或相邻电动计量阀的上秒流量（mB/s）三种模式间切换，同时设定 0% 至 90% 的下限百分比。用调度卡登记并接通工业信号线后，只要读数低于下限、所选方向无有效目标或仪表断电失联，控制器便会暂缓开启下一批生产，待读数恢复后自动继续。",
        "The field meter monitors energy, fluid level or flow on one adjacent face and works as a low-level interlock for a workshop controller. It draws 1 FE/t while active and lets you pick any of the six neighboring faces, switch between energy (FE), fluid level (mB) and an adjacent metering valve's throughput (mB/s), and set a minimum threshold from 0% to 90%. Once bound by dispatch card and wired with industrial signal cable, any reading below the minimum, missing target, power loss or cable disconnect pauses new batches on the controller until conditions recover."),
    "metering_valve": (
        "电动计量阀既可独立按设定流速泵送液体，也能接入车间控制器为相邻生产设备定量供液并在换产时回流余液。界面支持设定 25 至 1,000 mB/t 的流速、0 至 6,000 mB 的进液留用量以及手动退液，每次输液消耗 4 FE，收到红石信号或暂停时立即关阀。独立使用时，阀门按设定速率把超出留用量的液体从进液罐泵至出液罐。接入控制网时，将阀门紧贴受控机器放置、刷调度卡并接通工业信号线，再把阀门出口接到回流罐；阀门只向机器补足本批所缺的液体。换产时，先前供过液的阀门与机器会把下一批用不到的余液排往阀门出口，等外部管道抽空出口后再开新批次；未参与上批供液的其他阀门会保留原有库存。",
        "The motorized metering valve pumps fluids at a set rate when used alone, or doses exact batch amounts and drains obsolete fluids on recipe changeover when linked to a workshop controller. Configure flow from 25 to 1,000 mB/t, inlet reserve from 0 to 6,000 mB or manual draining to the outlet; each transfer costs 4 FE and a redstone signal or pause closes the valve. Standalone valves pump fluid above the reserve from inlet to outlet. In managed mode, place the valve directly beside the production machine, bind it with a dispatch card, wire it to the controller and pipe its outlet to a return tank so it feeds only the missing amount for the next batch. During a recipe changeover, the machine and any valve that supplied the previous fluid drain unused fluid into the return outlet and wait until external pipes clear it, while idle valves keep their stock."),
    "power_cabinet": (
        "智能配电柜从顶部和底部接入电源，并向东西南北四条水平支路按优先级和限流分配电力，四路总输出上限为 4,096 FE/t。在界面逐一选中水平方向后，可为每条支路设定 1 至 4 档优先级（1 最高）以及 0 至 4,096 FE/t 的功率上限；总电量不足时优先保障高优先级支路，各路功率上限始终生效。刷调度卡并接通工业信号线后，可指定一条优先保障支路，并在有生产订单、电量低于四分之一或仪表触发库存保护，以及公共水电站存在合同负荷时自动将其提至最高优先级。工业信号线断开后智能配电柜恢复本地优先级，暂停时切断全部输出。",
        "The smart switchboard accepts power on its top and bottom faces and distributes up to 4,096 FE/t total across four horizontal branches by priority and per-branch limit. Select each horizontal side in the interface to assign a priority from 1 (highest) to 4 and a branch cap from 0 to 4,096 FE/t; when supply is tight, higher-priority branches draw first while every branch cap always remains enforced. After binding with a dispatch card and wiring industrial signal cable to a workshop controller, choose a branch to promote to top priority automatically during active production orders, low charge below 25% or meter holds, or active public utility contracts. Disconnecting the cable reverts to local priority, and pausing cuts all output."),
    "service_station": (
        "公共水电站输入电力和水，可同时或单独提供工业供水加速、农田灌溉和经贸纪元公共水电合同交付。界面支持在综合服务、工业供水、农业灌溉和公共合同四档间切换。工业供水每秒消耗 160 FE 和 50 mB 水，为相邻正在运转的化工设备提供约 25% 的加工提速；农业灌溉每秒消耗 64 FE 和 100 mB 水，催熟同高度 9×9 格范围内的一株未成熟作物。将水电站紧贴经贸纪元的合作枢纽放置时，每刻最多交付 512 FE 和 20 mB 水，并只按对方实际接收量扣费结算；未签合同或交付量不足时，基础的工业供水与灌溉仍可照常运行，必要时也可切到单一模式专供车间或农田。接入工业信号线后，合同负荷还可联动智能配电柜优先保电。",
        "The public utility station takes power and water to run industrial machine cooling, crop irrigation and Monetera public utility contracts, either together or one mode at a time. Choose between combined, industry, irrigation and contracts in the interface. Industrial service spends 160 FE and 50 mB of water per second for each adjacent running chemical machine to boost its speed by 25%, while irrigation spends 64 FE and 100 mB of water per second to advance one immature crop within a 9 by 9 area at the station's height. Placed directly beside a Monetera cooperation hub, the station supplies up to 512 FE/t and 20 mB/t and bills only the amounts accepted; basic industrial cooling and irrigation remain available even without a contract or during supply shortfalls, and you can switch to a single mode to reserve stock. Wiring the station to a workshop controller lets a smart switchboard prioritize power during active contract demand."),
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

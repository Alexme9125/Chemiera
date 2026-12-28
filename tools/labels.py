"""Translations for equipment and oil extraction."""


def localize(zh, en):
    def pairs(prefix, lines):
        for row in lines.strip().splitlines():
            key, a, b = row.split('|')
            zh[prefix + key] = a
            en[prefix + key] = b
    pairs('', """
itemGroup.chera|化工纪元|Chemiera
info.chera.assemble|对控制器使用以装配，潜行使用可检查缺件|Use on a controller to build. Sneak to inspect missing parts.
info.chera.dose|第 %s 罐 · 每次 %s mB · %s %s mB|Tank %s · Dose %s mB · %s %s mB
info.chera.lava|前方 %s 格有熔岩|Lava %s blocks ahead
info.chera.water|前方 %s 格有水|Water %s blocks ahead
info.chera.ore|发现 %s · %s|Located %s at %s
info.chera.missing|需要 %s · 检查位置 %s|Need %s at %s
info.chera.built|已放置 %s 个部件 · 结构共 %s 个部件|Placed %s parts · %s total
info.chera.monitor|%s · %s FE · %s|%s · %s FE · %s
info.chera.search|附近油田中心 X %s  Z %s|Nearby field at X %s  Z %s
info.chera.survey|储量 %s mB · %s mB/s · 可用 %s|Reserve %s mB · %s mB/s · Treatments %s
info.chera.method.1|注水|Water
info.chera.method.2|注气|Gas
info.chera.method.4|化学驱油|Chemical
""")
    pairs('gui.chera.oil.', """
dry|未探明油田|No deposit
rig|井架不完整|Rig frame incomplete
ready|钻井完成，原位换装抽油机|Bore ready. Replace with a pumpjack.
drill|等待采矿管道与泥浆|Needs mining pipes and mud
drilling|钻井中|Drilling
site|请先在原位钻井|Drill a well here first
empty|油田已永久枯竭|Permanently depleted
full|原油罐已满|Crude oil tank full
power|供电不足|Insufficient power
producing|抽油中|Pumping oil
treat|停产，等待新的驱油措施|Apply an unused treatment
used|该油田已用过此措施|Treatment already used
busy|另一口井正在驱油|Another well is treating this field
inject|驱油中|Injecting
restored|驱油完成，恢复生产|Production restored
""")
    for i, suffix in enumerate(('ready','running','power','blocked','tank_upgrade','tray_upgrade','need_catalyst','paused','assembly','missing','spent')):
        for lang in (zh,en):
            lang['info.chera.fault.'+str(i)] = lang['gui.chera.'+suffix]

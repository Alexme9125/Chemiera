"""Crafting layouts. Ingredients follow the order of first use in the pattern."""
from model import craft, crafts, workshop

crafts("""
pyrolyzer pyrolyzer ICI/GMG/IFI m.iron_plate m.circuit v.glass m.machine v.furnace
ash_fertilizer m.fertilizer:3 * plant_ash v.bone_meal
""")

workshop("compressor", "m.iron_dust", 2, "iron_catalyst", 1)
workshop("compressor", "char_dust", 3, "carbon_electrode", 1)
workshop("compressor", "aluminium_ingot", 1, "aluminium_plate", 1)
workshop("macerator", "barite", 1, "barite_powder", 1)

crafts("""
filter_mesh filter_mesh:2 SIS/ISI/SIS v.string v.iron_bars
slow_mill slow_mill SIS/CMC/SPS v.stone m.iron_shaft m.circuit m.machine m.iron_plate
dissolver dissolver GSG/TMT/ICI v.glass m.iron_shaft m.iron_tank m.machine m.iron_plate m.circuit
filter filter IWI/GMG/ICI m.iron_plate filter_mesh v.glass m.machine m.circuit
crystallizer crystallizer GGG/PMP/CHC v.glass m.copper_plate m.machine m.circuit m.coil
refractory refractory_brick:4 BSB/ICI/BSB v.brick v.sand m.iron_plate v.clay_ball
molten_electrolyzer molten_electrolyzer ECE/BRB/SMS carbon_electrode m.advanced_circuit refractory_brick m.iron_tank m.steel_casing m.machine
freezer freezer PEP/CKC/TMT m.copper_plate m.compressor m.circuit m.coolant_cell m.iron_tank m.machine
condenser condenser:2 PGP/CTC/PGP m.copper_plate v.glass m.coil m.iron_tank
vacuum_still vacuum_still GCG/TPT/AMA v.glass condenser m.iron_tank m.pump aluminium_plate m.machine
catalytic_pool catalytic_pool ATA/GPG/CRC aluminium_plate m.iron_tank m.reinforced_glass m.chemical_reaction_pool m.advanced_circuit refractory_brick
steel_mold steel_mold P_P/P_P/PPP m.steel_plate
polymer_press polymer_press PEP/RMR/CSC v.piston m.electric_motor m.rubber m.machine m.advanced_circuit steel_mold
casing casing:4 SAS/BMB/SAS m.steel_plate aluminium_plate refractory_brick m.machine
tower_segment tower_segment:2 PGP/WTW/PGP aluminium_plate m.reinforced_glass filter_mesh casing
reaction_chamber reaction_chamber:2 CLG/ATA/GLC m.advanced_circuit lining m.reinforced_glass casing m.steel_tank
electrode_block electrode_block:2 ECE/SMS/ECE carbon_electrode m.insulated_copper_cable m.steel_plate casing
drilling_rig drilling_rig PSP/MAM/DCD m.mining_pipe m.steel_shaft m.electric_motor m.advanced_machine manganese_steel sensor
pumpjack pumpjack SCS/HMP/ATA m.steel_shaft bearing hydraulic_cylinder m.advanced_machine m.pump m.steel_plate m.steel_tank
distillation_tower distillation_tower GCG/TMT/ARA m.reinforced_glass condenser tower_segment m.advanced_machine casing m.advanced_circuit
""")

crafts("""
potash_fertilizer potash_fertilizer:2 * potash v.bone_meal
chloride_fertilizer potash_fertilizer:3 * potassium_chloride potassium_chloride v.bone_meal
sulfate_fertilizer potash_fertilizer:3 * potassium_sulfate v.bone_meal
phosphate_fertilizer phosphate_fertilizer:2 * superphosphate v.dirt
diammonium_fertilizer phosphate_fertilizer:4 * ammonium_phosphate v.dirt
nitrogen_fertilizer nitrogen_fertilizer:3 * ammonium_sulfate v.dirt
urea_fertilizer nitrogen_fertilizer:4 * urea v.dirt
nitrate_fertilizer nitrogen_fertilizer:3 * calcium_nitrate v.dirt
bicarbonate_fertilizer nitrogen_fertilizer:2 * ammonium_bicarbonate v.dirt
compound_fertilizer compound_fertilizer:4 * nitrogen_fertilizer phosphate_fertilizer potash_fertilizer
blend_fertilizer m.fertilizer:4 * compound_fertilizer
nitrogen_blend m.fertilizer:2 * nitrogen_fertilizer
phosphate_blend m.fertilizer:2 * phosphate_fertilizer
potash_blend m.fertilizer:2 * potash_fertilizer
alumina_charge alumina_charge * alumina alumina char_dust char_dust char_dust
copper_catalyst copper_catalyst * m.copper_dust m.copper_dust activated_carbon
acid_catalyst acid_catalyst * aluminium_chloride silica_gel m.silicon_dioxide_dust
oxide_catalyst oxide_catalyst * pyrolusite_powder m.iron_dust alumina
carbon_support carbon_support:2 * activated_carbon activated_carbon silica_gel
zeolite_catalyst advanced_zeolite_catalyst SAS/CRC/SAS m.silicon_dioxide_dust alumina carbon_support rare_earth_concentrate
metal_catalyst advanced_metal_catalyst III/CSC/III m.iron_dust m.copper_dust carbon_support
polymer_catalyst advanced_polymer_catalyst AOA/CSC aluminium_chloride titanium_dioxide carbon_support m.silicon_dioxide_dust
manganese_cell dry_manganese_pack CPC/IGI/CSC char_dust pyrolusite_powder m.iron_casing v.redstone zinc_ingot
magnet magnet:2 III/RCR/III m.iron_dust rare_earth_alloy m.coil
detector detector:2 GCG/SRS/GCG v.glass cinnabar conductive_paste m.circuit
optical_crystal optical_crystal:2 GSG/ARA/GSG v.glass m.silicon_dioxide_dust aluminium_plate realgar
sensor sensor:4 SDS/CGC/OPO conductive_paste detector m.circuit gallium_ingot optical_crystal aluminium_plate
sensor_standard sensor SDS/CAC/OPO conductive_paste detector m.circuit m.advanced_circuit optical_crystal aluminium_plate
""")

crafts("""
prospector prospector _S_/ACA/MBM sensor aluminium_plate m.advanced_scanner magnet manganese_cell
pipette pipette _S_/GLG/_C_ seal v.glass lining m.circuit
assembler assembler MCM/PAP/IBI m.electric_motor sensor composite_plate m.advanced_circuit insulator manganese_cell
drilling_mud drilling_mud:4 * barite_powder v.clay_ball v.clay_ball soap
recovered_drilling_mud drilling_mud:4 * barium_sulfate v.clay_ball v.clay_ball soap
displacement_agent displacement_agent:2 * soap soap polyethylene m.sodium_sulfate_dust
asphalt_mix asphalt_mix:12 * pitch v.gravel v.gravel v.sand
tailings_asphalt asphalt_mix:16 * pitch spent_tailings spent_tailings v.gravel
asphalt asphalt:2 MM/MM asphalt_mix
tunnel_segment tunnel_segment:12 SCS/GAG/SCS v.stone m.iron_plate m.gypsum_dust composite_plate
gangue_lining tunnel_segment:16 SGS/CAC/SGS spent_tailings m.gypsum_dust m.iron_plate composite_plate
hydraulic_cylinder hydraulic_cylinder:2 PLP/SRS/PLP m.steel_plate solid_lubricant seal m.steel_shaft
bearing bearing:4 AMA/SLI/AMA aluminium_plate manganese_steel seal solid_lubricant insulator
diesel_engine diesel_engine PHP/BMB/ICI v.piston hydraulic_cylinder bearing m.advanced_machine insulator m.advanced_circuit
chassis chassis MBM/HCH/MBM manganese_steel bearing hydraulic_cylinder casing
drive_battery drive_battery ISI/BCB/IPI insulator conductive_paste m.lithium_iron_phosphate_battery m.advanced_circuit composite_plate
drive_conversion_kit drive_conversion_kit MIM/BCB/APA m.electric_motor insulator drive_battery sensor magnet composite_plate
excavator excavator _HH/_CM/BED hydraulic_cylinder sensor manganese_steel chassis diesel_engine m.steel_plate
bulldozer bulldozer MMM/HCH/BEB manganese_steel hydraulic_cylinder sensor chassis diesel_engine
tunnel_borer tunnel_borer TMT/HCH/BEB titanium_ingot manganese_steel hydraulic_cylinder sensor chassis diesel_engine
reinforced_tunnel_borer tunnel_borer VRV/HCH/BEB vanadium_steel m.diamond_drill hydraulic_cylinder sensor chassis diesel_engine
road_roller road_roller _S_/MEM/BPB sensor manganese_steel diesel_engine bearing chassis
engineering_helmet engineering_helmet ASA/VCV aluminium_plate sensor visor m.advanced_circuit
engineering_chestplate engineering_chestplate T_T/PEP/IBI titanium_ingot composite_plate m.electric_jetpack insulator m.energy_crystal
engineering_leggings engineering_leggings PMP/H_H/B_B composite_plate magnet hydraulic_cylinder bearing
engineering_boots engineering_boots M_M/S_S/A_A magnet seal aluminium_plate
""")
for slot in ("helmet", "chestplate", "leggings", "boots"):
    craft("quantum_engineering_" + slot, "quantum_engineering_" + slot,
          "IPI/EQA/IPI", "insulator", "composite_plate", "engineering_" + slot,
          "m.quantum_" + slot, "m.alloy")
crafts("""
resin_fabric resin_fabric:2 FUF/ACA/FUF woven_fiber urea_resin acetate_film m.carbon_fibre
phenolic_sheet phenolic_sheet:2 FPF/CMC/FPF woven_fiber phenolic m.carbon_fibre acetate_film
""")

# The crushed-ore charge requires Ecolera and is registered by the host overlay.
crafts("""
iron_charge carbon_iron_charge * v.iron_ingot char_dust
dust_charge carbon_dust_charge * m.iron_dust char_dust
reduced_iron_charge carbon_iron_charge * reduced_iron char_dust
pickled_casing casing:4 SAS/BM_/SAS clean_steel_plate aluminium_plate refractory_brick m.machine
battery_separator battery_separator:2 * v.paper v.paper m.rubber
copper_clad_board copper_clad_board:2 CC/II m.copper_plate m.iron_plate
vanadium_catalyst vanadium_catalyst * vanadium_oxide m.silicon_dioxide_dust m.silicon_dioxide_dust
""")

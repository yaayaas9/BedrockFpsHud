import json,os,zipfile
from PIL import Image,ImageDraw
R='/home/claude/fp/'; P=R+'pack/'; os.makedirs(P+'ui/fpshud',exist_ok=True)
def w(p,o): open(P+p,'w').write(json.dumps(o,indent=1))
V=[1,4,0]
w('manifest.json',{"format_version":2,"header":{"name":"Bedrock FPS HUD","description":"Made by Yousef. Shows your real FPS in the top left. Needs the matching server mod and Enable Client Diagnostics in Creator settings.","uuid":"5b0d3c9e-41f7-4d2a-9a86-c7e2f1b80d53","version":V,"min_engine_version":[1,21,0]},
 "modules":[{"type":"resources","uuid":"f2a86e17-0c5b-4e94-b3d1-68a9d4c07e2f","version":V}]})
# Always there but empty: keeps the newest FPS message while other mods' messages pass by
data={"type":"panel","size":[0,0],"bindings":[{"binding_name":"#tip_text","binding_condition":"always"},{"binding_name":"#tip_text","binding_name_override":"#preserved_text","binding_condition":"visibility_changed"},
 {"binding_type":"view","source_property_name":"(not (#tip_text = #preserved_text) and not ((#tip_text - $update_string) = #tip_text))","target_property_name":"#visible"}]}
def v(expr,target): return {"binding_type":"view","source_control_name":"fpshud_data","resolve_sibling_scope":True,"source_property_name":expr,"target_property_name":target}
# Ready-made letters and digits, each switched on by its own token, like the minimap's N E S W. A hidden one takes no room
def on(t): return v(f"(not ((#preserved_text - 'w{t}') = #preserved_text))","#visible")
def word(t,token): return {"type":"label","text":t,"localize":False,"shadow":True,"color":[1,1,1],"layer":20,"bindings":[on(token)]}
def gap(n,token): return {f"gap{n}":{"type":"panel","size":[4,10],"bindings":[on(token)]}}
def number(first): return [{f"{chr(ord(first)+k)}{d}":word(str(d),f"{chr(ord(first)+k)}{d}")} for k in range(4) for d in (range(10) if k else (1,))]
# Bedrock takes text that starts with a bracket for a formula and drops it, so a colour code goes first
F="\u00a7f"
line=[{"fpshud_data":data},{"push":{"type":"panel","size":["fill",1],"bindings":[on("S")]}},{"waiting":word("FPS: no reports from your game","T1")}]
line+=number('A')+[gap(1,'Z1'),{"w1":word("FPS",'Z1')},gap(2,'Z2'),{"w2":word(F+"(",'Z2')}]
line+=[{"w3":word("avg.",'Z3')},gap(3,'Z3')]+number('E')
line+=[gap(4,'Z4'),{"w4":word("/",'Z4')},gap(5,'Z4'),{"w5":word(F+"1% low",'Z5')},gap(6,'Z5')]+number('I')
line+=[gap(7,'Z6'),{"w6":word("/",'Z6')},gap(8,'Z6'),{"w7":word(F+"0.1% low",'Z7')},gap(9,'Z7')]+number('M')+[{"w8":word(")",'Z8')}]
w('ui/fpshud/ui.json',{"namespace":"fpshud",
 "fps":{"type":"stack_panel","orientation":"vertical","size":["100% - 6px","100%c"],"$update_string":"geyseropt:cooldown:","controls":[{"fpshud_data":data},
  {"room":{"type":"panel","size":["100%",68],"bindings":[on("R")]}},{"row":{"type":"stack_panel","orientation":"horizontal","size":["100%",10],"controls":line}}]},
 "keeper":{**data,"$update_string":"geyseropt:cooldown:"},
 "space":{"type":"panel","size":["100%",12],"bindings":[on('Q')]}})
w('ui/_ui_defs.json',{"ui_defs":["ui/fpshud/ui.json"]})
# Top left like Java, with an empty row at the top of the game's own list so the Position line moves down under it
w('ui/hud_screen.json',{"namespace":"hud",
 "root_panel":{"modifications":[{"array_name":"controls","operation":"insert_back","value":[{"bedrock_fps@fpshud.fps":{"anchor_from":"top_left","anchor_to":"top_left","offset":[3,2],"layer":2}}]}]},
 "root_panel/chat_stack":{"modifications":[{"array_name":"controls","operation":"insert_front","value":[{"fpshud_data@fpshud.keeper":{}},{"fpshud_space@fpshud.space":{}}]}]}})
ic=Image.new('RGBA',(128,128),(24,26,32,255)); d=ImageDraw.Draw(ic)
F={'F':["111","1..","11.","1..","1.."],'P':["111","1.1","111","1..","1.."],'S':["111","1..","111","..1","111"]}
for k,c in enumerate('FPS'):
    for y,r in enumerate(F[c]):
        for x,b in enumerate(r):
            if b=='1': d.rectangle((16+k*34+x*9,41+y*9,24+k*34+x*9,49+y*9),fill=(120,230,110,255))
ic.save(P+'pack_icon.png')
z=zipfile.ZipFile(R+'dist/Bedrock_FPS_HUD.mcpack','w',zipfile.ZIP_DEFLATED)
for a,_,fs in os.walk(P):
    for n in sorted(fs): z.write(os.path.join(a,n),os.path.relpath(os.path.join(a,n),P))
z.close(); print('pack ok')

"""Register the coordinated Sans stance without granting Authority or a second resource pool."""
from pathlib import Path
import json

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json'
    catalog=json.loads(path.read_text(encoding='utf-8'))
    skill={'id':'sans_absolute_judgment','family':'sans','name':'Hunter Absolute Judgment',
        'summary':'Absolute Judgment — Sans Transcendence',
        'detail':'A finite coordinated stance adapts a small shared skull/bone allocation to actual threats. Native resource upkeep respects saved reserves. Charged guards protect eligible nearby allies, counter real interceptions and support finite safe evasions. Configure or dismiss it through family controls; massive manual walls are never automatically invoked.',
        'color':'LIGHT_PURPLE','cost':'APEX','cooldown_ticks':800,'tier':'transcendence','npc_mastery':'transcendent',
        'operators':[{'type':'beam','visual':'sans_blaster','node_count':16,'formation':'orbit','mode':'independent',
            'behavior':'absolute_judgment','range':32,'damage':10,'capacity':8,'charge_ticks':12,'duration_ticks':600,'firing_gap':2}]}
    catalog['abilities']=[a for a in catalog['abilities']if a['id']!=skill['id']]+[skill]
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Registered Absolute Judgment: one controller, at most sixteen dynamically allocated nodes.')

if __name__=='__main__':main()

import json
from collections import Counter
from pathlib import Path

DATA=Path(__file__).resolve().parents[1]/"addon/src/main/resources/data/huntersgates"
def load_contract():
    catalog=json.loads((DATA/"equipment/catalog.json").read_text())
    return catalog,catalog["manufacturing_contract"]

def load_recipe(id):
    return json.loads((DATA/"recipe"/(id.split(":")[1]+".json")).read_text())

def expand_route(route,by_recipe):
    """Consume each declared intermediate exactly once; do not expand external catalysts."""
    inventory=Counter(route["raw_inputs"])
    total_mana=total_time=0
    for id in route["stages"]:
        stage=by_recipe[id]
        required=Counter(stage["inputs"])
        if required-inventory:
            raise AssertionError("Missing or double-consumed preparation input: "+id)
        inventory.subtract(required)
        inventory[stage["output"]]+=1
        total_mana+=stage["mana"]
        total_time+=stage["time_ticks"]
    if +inventory!=Counter({route["output"]:1}):
        raise AssertionError("Unexpected leftover or output for "+route["output"])
    return total_mana,total_time

"""Read the pinned MTR classes with jawa 2.2.0; never start a JVM."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import zipfile

from jawa.cf import ClassFile

PIN = "ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa"
SIZE = 110673298
METHODS = {
    "org/mtr/core/data/Siding": {
        "serializeFullData", "init", "simulateVehicles", "iterateVehicles",
        "lambda$simulateVehicles$10", "lambda$simulateVehicles$9", "lambda$init$3",
    },
    "org/mtr/core/data/Vehicle": {"getIsOnRoute", "closeToDepot", "simulate", "simulateInDepot"},
    "org/mtr/core/generated/data/VehicleSchema": {"serializeData"},
    "org/mtr/core/data/NameColorDataBase": set(),
    "org/mtr/core/generated/data/NameColorDataBaseSchema": {"serializeData"},
}


def constant(cf, index):
    item = cf.constants[index]
    if hasattr(item, "class_") and hasattr(item, "name_and_type"):
        return item.class_.name.value + "." + item.name_and_type.name.value + item.name_and_type.descriptor.value
    if hasattr(item, "name"):
        return str(item.name.value)
    if hasattr(item, "string"):
        return repr(item.string.value)
    if hasattr(item, "value"):
        return repr(item.value)
    if hasattr(item, "method_attr_index"):
        n = item.name_and_type
        bootstrap = cf.attributes.find_one(name="BootstrapMethods").table[item.method_attr_index]
        targets = []
        for argument in bootstrap.bootstrap_args:
            handle = cf.constants[argument]
            if hasattr(handle, "reference") and hasattr(handle.reference, "class_"):
                ref = handle.reference
                targets.append(ref.class_.name.value + "." + ref.name_and_type.name.value + ref.name_and_type.descriptor.value)
        return f"bootstrap={item.method_attr_index}, name={n.name.value}, descriptor={n.descriptor.value}, targets={targets}"
    return str(item)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    raw = args.jar.read_bytes()
    if len(raw) != SIZE or hashlib.sha256(raw).hexdigest() != PIN:
        raise ValueError("The MTR input is not the exact committed dependency")
    args.output.mkdir(parents=True, exist_ok=True)
    rows = ["Derived bytecode inspection, not a runtime trace.",
            "Branch operands below are relative JVM instruction offsets.", ""]
    classes = []
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        for name, selected in METHODS.items():
            body = archive.read(name + ".class")
            cf = ClassFile(io.BytesIO(body))
            record = {"member": name + ".class", "bytes": len(body),
                      "sha256": hashlib.sha256(body).hexdigest(),
                      "superclass": cf.super_.name.value, "methods": []}
            rows.append("CLASS " + name + " extends " + cf.super_.name.value)
            for method in cf.methods:
                constructor = method.name.value == "<init>" and "ReaderBase" in method.descriptor.value
                if method.code is None or (method.name.value not in selected and not constructor):
                    continue
                title = method.name.value + method.descriptor.value
                record["methods"].append(title)
                rows.append("METHOD " + title)
                for instruction in method.code.disassemble():
                    values = [constant(cf, op.value) if op.op_type.name == "CONSTANT_INDEX" else str(op.value)
                              for op in instruction.operands]
                    rows.append(f"{instruction.pos:5} {instruction.mnemonic} " + ", ".join(values))
                rows.append("")
            classes.append(record)
    (args.output / "native-bytecode.txt").write_text("\n".join(rows) + "\n", encoding="utf-8")
    (args.output / "native-source-manifest.json").write_text(json.dumps({
        "kind": "pinned_native_bytecode_source_binding",
        "jar": {"filename": args.jar.name, "bytes": SIZE, "sha256": PIN},
        "decoder": "jawa 2.2.0, Python; no JVM", "classes": classes,
    }, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()

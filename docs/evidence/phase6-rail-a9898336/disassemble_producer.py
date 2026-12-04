"""Read pinned SLR bytecode with pure Python; never launches a JVM.

Usage: python disassemble_producer.py SLR_JAR OUTPUT_TEXT
Requires jawa==2.2.0 on Python's import path. The input hash is mandatory.
Output is disassembly, not recovered original Java source. Branch operands are
relative bytecode offsets. Original class LineNumberTable entries are retained.
"""
import hashlib
from io import BytesIO
from pathlib import Path
import sys
import zipfile

from jawa.cf import ClassFile

EXPECTED_JAR = "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb"
CLASS_PATH = "net/solocraft/worldgen/VillageUtilityStructureInjector.class"
EXPECTED_CLASS = "872eccfe7ca2610af1366d6aa45965e84ec0cebdf16ecbf7a35a050366ea713c"
METHODS = {"inject", "addPiece", "placementAt", "surfaceHeight", "<clinit>"}


def label(constant):
    if hasattr(constant, "class_") and hasattr(constant, "name_and_type"):
        return (constant.class_.name.value + "." + constant.name_and_type.name.value
                + constant.name_and_type.descriptor.value)
    if hasattr(constant, "string"):
        return repr(constant.string.value)
    if hasattr(constant, "name"):
        return str(constant.name.value)
    return repr(getattr(constant, "value", constant))


def disassemble(jar):
    digest = hashlib.sha256()
    with jar.open("rb") as stream:
        for chunk in iter(lambda: stream.read(65536), b""):
            digest.update(chunk)
    assert digest.hexdigest() == EXPECTED_JAR, "Unexpected SLR JAR"
    with zipfile.ZipFile(jar) as archive:
        raw = archive.read(CLASS_PATH)
    assert hashlib.sha256(raw).hexdigest() == EXPECTED_CLASS, "Unexpected producer class"
    parsed = ClassFile(BytesIO(raw))
    lines = ["Pure-Python static bytecode disassembly; no JVM execution.",
             "Input SLR1.3.3.jar SHA256 " + EXPECTED_JAR,
             "Member " + CLASS_PATH,
             "Class SHA256 " + EXPECTED_CLASS,
             "LineNumberTable labels are original; branch operands are relative offsets."]
    for method in parsed.methods:
        if method.name.value not in METHODS or not method.code:
            continue
        lines += ["", "METHOD " + method.name.value + method.descriptor.value]
        table = method.code.attributes.find_one(name="LineNumberTable")
        numbers = {item.start_pc: item.line_number for item in table.line_no} if table else {}
        for instruction in method.code.disassemble():
            if instruction.pos in numbers:
                lines.append("  SOURCE_LINE " + str(numbers[instruction.pos]))
            operands = [label(parsed.constants[value.value]) if value.op_type.name == "CONSTANT_INDEX"
                        else str(value.value) for value in instruction.operands]
            lines.append(f"  {instruction.pos:04d} {instruction.mnemonic}" + (" " + " | ".join(operands) if operands else ""))
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    output = disassemble(Path(sys.argv[1]))
    Path(sys.argv[2]).write_text(output)
    print(hashlib.sha256(output.encode()).hexdigest())

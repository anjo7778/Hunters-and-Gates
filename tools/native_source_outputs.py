"""Read exact native output inventories for legacy and isolated stock profiles."""
from pathlib import Path
import hashlib


def compiled_inventory(build, manifest, sets):
    def require(value, message):
        if not value:
            raise ValueError(message)

    schema = manifest.get("schema")
    require(type(schema) is int and schema in (1, 2), "Unknown native input manifest schema")
    expected = {name: ["classes/java/" + ("cityProvider-metadata" if schema == 2 and name == "cityProvider" else name),
                       "resources/" + ("cityProvider-metadata" if schema == 2 and name == "cityProvider" else name)]
                for name in sets}
    if schema == 2:
        require(manifest.get("output_directories") == expected,
                "Native output directories differ from the isolated stock metadata profile")
    else:
        require("output_directories" not in manifest, "Legacy native input manifest cannot redirect outputs")
    result = {}
    build = Path(build).resolve()
    for name, folders in expected.items():
        for relative in folders:
            folder = build / relative
            require(folder.resolve().is_relative_to(build), "Native compiled output escaped its build directory")
            for node in (folder, *folder.parents):
                require(not node.is_symlink() and not (hasattr(node, "is_junction") and node.is_junction()),
                        "Linked native compiled output cannot substitute original bytes")
                if node == build:
                    break
            for path in folder.rglob("*"):
                require(not path.is_symlink() and not (hasattr(path, "is_junction") and path.is_junction()),
                        "Linked native compiled input cannot substitute original bytes")
                if path.is_file():
                    key = name + "/" + path.relative_to(folder).as_posix()
                    require(key not in result, "Duplicate native compiled/resource identity")
                    result[key] = hashlib.sha256(path.read_bytes()).hexdigest()
    return result

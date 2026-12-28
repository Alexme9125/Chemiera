"""Generate the cross-loader Chemiera registry, production and crafting tables."""
import sys
sys.dont_write_bytecode = True

from catalogue import export
import industry
import assembly
from model import export_recipes
from catalogue import EXTENSIONS, write_table

for bundle in EXTENSIONS:
    bundle.recipes()


def export_text():
    rows = {}
    for bundle in EXTENSIONS:
        for key, (zh, en) in bundle.TITLES.items():
            rows["process", key] = zh, en, bundle.NOTES[key]
        for name in ("WIKI", "LANG", "GUI"):
            for key, (zh, en) in getattr(bundle, name, {}).items():
                rows["guide" if name == "WIKI" else "text", key] = zh, en, ""
    write_table("extensions", "type id zh en note",
                ((kind, key, *row) for (kind, key), row in sorted(rows.items())))


if __name__ == "__main__":
    from audit import check_all
    check_all()
    export()
    export_recipes()
    export_text()

"""Generate the cross-loader Chemiera registry, production and crafting tables."""
import sys
sys.dont_write_bytecode = True

from catalogue import export
import industry
import assembly
from model import export_recipes

if __name__ == "__main__":
    from audit import check_all
    check_all()
    export()
    export_recipes()

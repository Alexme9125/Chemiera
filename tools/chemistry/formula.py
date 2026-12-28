"""Check conservation on the chemical model independently of the game's batch units."""
from collections import Counter
import re


# Only elements in the handbook. A typo such as a lower-case L for I must not
# get through just because it occurs on both sides of an equation.
ELEMENTS = set(("H He Li Be B C N O F Ne Na Mg Al Si P S Cl Ar K Ca Sc Ti V Cr Mn "
                "Fe Co Ni Cu Zn Ga Ge As Se Br Kr Rb Sr Y Zr Nb Mo Tc Ru Rh Pd Ag "
                "Cd In Sn Sb Te I Xe Cs Ba La Ce Pr Nd Sm Gd W Pt Au Hg Pb").split())
SUBS = str.maketrans("0123456789", "₀₁₂₃₄₅₆₇₈₉")


def number(s, i):
    match = re.match(r"[1-9][0-9]*", s[i:])
    return (int(match[0]), i + len(match[0])) if match else (1, i)


def counts(s, n, i=0, stop=None):
    result = Counter()
    while i < len(s) and s[i] != stop:
        x = s[i]
        if x in "([":
            group, i = counts(s, n, i+1, ")" if x == "(" else "]")
        elif x in "-=":
            i += 1
            continue
        else:
            element = re.match(r"[A-Z][a-z]?", s[i:])
            if not element or element[0] not in ELEMENTS:
                raise ValueError("Unknown element in %s at %s" % (s, i))
            group = {element[0]: 1}
            i += len(element[0])
        if s[i:i+1] == "n":
            mult, i = n, i + 1
        else:
            mult, i = number(s, i)
        for key, val in group.items():
            result[key] += val * mult
    if not result or stop and i == len(s):
        raise ValueError("Missing group in " + s)
    return result, i + (1 if stop else 0)


def side(s, n):
    result = Counter()
    for term in s.split(" + "):
        part = term.strip().rstrip("↓↑")
        scale, i = number(part, 0)
        if part[i:i+1] == "n":
            scale *= n
            i += 1
        if part.endswith(("⁺", "⁻")):
            result["charge"] += scale * (1 if part[-1] == "⁺" else -1)
            part = part[:-1]
        for formula in part[i:].strip().split("·"):
            factor, j = number(formula, 0)
            for elem, amount in counts(formula, n, j)[0].items():
                result[elem] += scale * factor * amount
    return result


def check(raw):
    """Validate coefficients for both a single repeat and a chain of repeats."""
    if not raw:
        return ""
    left, right = re.split(" → | ⇌ ", raw)
    for n in (1, 9):
        a = side(left, n)
        b = side(right, n)
        if a - b or b - a:
            raise ValueError(f"{raw} | unmatched {a-b} → {b-a}")
    # Stoichiometric and hydrate coefficients stay full size.
    pretty = re.sub(r"(?<=[A-Za-z)\]])[0-9]+", lambda m: m[0].translate(SUBS), raw)
    return pretty.replace("]n", "]ₙ").replace("-", "–")

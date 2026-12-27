#!/usr/bin/env python3
"""ZX Launcher CI Quality Gates (pure Python 3 stdlib).

Verifies:
1. All XML files under lawnchair/res/ parse cleanly.
2. EN <-> TH string parity, identical format specifiers, and escaped straight apostrophes
   for all zx_*, qs_tile_*, and gesture_handler_* keys.
3. @Keep annotations and dual ProGuard coverage (proguard.pro & proguard.flags) for
   @Serializable models, AppWidgetProvider, Service/JobService/TileService,
   BroadcastReceiver, and ComponentActivity classes under com.zzxxzzxxzx.zxlauncher.
"""

from __future__ import annotations

import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES_DIR = ROOT / "lawnchair" / "res"
EN_STRINGS = RES_DIR / "values" / "strings.xml"
TH_STRINGS = RES_DIR / "values-th" / "strings.xml"
ZX_SRC = ROOT / "lawnchair" / "src" / "com" / "zzxxzzxxzx" / "zxlauncher"
PROGUARD_PRO = ROOT / "proguard.pro"
PROGUARD_FLAGS = ROOT / "proguard.flags"

SPEC_RE = re.compile(r"%(?:\d+\$)?[-#+0(]*(?:\d+)?(?:\.\d+)?[sdifxXoecEgGaAbBhH%]")
ZX_PREFIXES = ("zx_", "qs_tile_", "gesture_handler_")
UNESCAPED_APOS_RE = re.compile(r"(?<!\\)'")
COMPONENT_DECL_RE = re.compile(
    r"((?:@[A-Za-z0-9_().=,\s]+\n\s*)*)"
    r"(?:(?:public|internal|open|sealed|data|abstract)\s+)*"
    r"(?:class|object|enum\s+class)\s+([A-Za-z0-9_]+)"
    r"[^{;\n]*(?::\s*([^{]+))?",
    re.MULTILINE,
)
TARGET_SUPERTYPES = (
    "AppWidgetProvider",
    "BaseZxWidgetProvider",
    "Service",
    "JobService",
    "TileService",
    "NotificationListenerService",
    "BroadcastReceiver",
    "ComponentActivity",
    "AppCompatActivity",
)


def check_xml_well_formed(errors: list[str]) -> int:
    count = 0
    for xml_path in sorted(RES_DIR.rglob("*.xml")):
        count += 1
        try:
            ET.parse(xml_path)
        except ET.ParseError as exc:
            errors.append(f"[XML] {xml_path.relative_to(ROOT)}: {exc}")
    return count


def load_strings(path: pathlib.Path) -> dict[str, str]:
    root = ET.parse(path).getroot()
    out: dict[str, str] = {}
    for elem in root.findall("string"):
        name = elem.attrib.get("name")
        if name:
            out[name] = "".join(elem.itertext())
    return out


def extract_specs(text: str) -> list[str]:
    return sorted(s for s in SPEC_RE.findall(text) if s != "%%")


def check_string_parity(errors: list[str]) -> int:
    en = load_strings(EN_STRINGS)
    th = load_strings(TH_STRINGS)
    zx_keys = sorted(k for k in en if k.startswith(ZX_PREFIXES))
    for key in zx_keys:
        if key not in th:
            errors.append(f"[I18N] Missing Thai translation for '{key}' in values-th/strings.xml")
            continue
        en_specs = extract_specs(en[key])
        th_specs = extract_specs(th[key])
        if en_specs != th_specs:
            errors.append(
                f"[I18N] Format specifier mismatch for '{key}': EN={en_specs} vs TH={th_specs}"
            )
        if UNESCAPED_APOS_RE.search(en[key]):
            errors.append(f"[I18N] Unescaped apostrophe in EN string '{key}': {en[key]!r}")
        if UNESCAPED_APOS_RE.search(th[key]):
            errors.append(f"[I18N] Unescaped apostrophe in TH string '{key}': {th[key]!r}")
    return len(zx_keys)


def package_covered(pkg: str, pg_text: str) -> bool:
    parts = pkg.split(".")
    for i in range(len(parts), 2, -1):
        prefix = ".".join(parts[:i])
        if f"-keep class {prefix}.**" in pg_text or f"-keep class {prefix}." in pg_text:
            return True
    return False


def check_keep_and_proguard(errors: list[str]) -> int:
    pg_pro = PROGUARD_PRO.read_text(encoding="utf-8")
    pg_flags = PROGUARD_FLAGS.read_text(encoding="utf-8")
    checked = 0
    for kt_path in sorted(ZX_SRC.rglob("*.kt")):
        content = kt_path.read_text(encoding="utf-8")
        pkg_match = re.search(r"^\s*package\s+([A-Za-z0-9_.]+)", content, re.MULTILINE)
        if not pkg_match:
            continue
        pkg = pkg_match.group(1)
        rel = kt_path.relative_to(ROOT)

        for match in COMPONENT_DECL_RE.finditer(content):
            annotations, cls_name, supertypes = match.group(1) or "", match.group(2), match.group(3) or ""
            is_serializable = "@Serializable" in annotations
            is_component = any(re.search(rf"\b{st}\b", supertypes) for st in TARGET_SUPERTYPES)
            if not (is_serializable or is_component):
                continue
            checked += 1
            if "@Keep" not in annotations:
                errors.append(f"[R8] Missing @Keep on {cls_name} in {rel}")
            if not package_covered(pkg, pg_pro):
                errors.append(f"[R8] Package '{pkg}' not covered in proguard.pro (for {cls_name})")
            if not package_covered(pkg, pg_flags):
                errors.append(f"[R8] Package '{pkg}' not covered in proguard.flags (for {cls_name})")
    return checked


def main() -> int:
    errors: list[str] = []
    xml_count = check_xml_well_formed(errors)
    str_count = check_string_parity(errors)
    r8_count = check_keep_and_proguard(errors)

    if errors:
        print(f"ZX Quality Gates FAILED ({len(errors)} issues):", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print(
        f"ZX Quality Gates PASSED: {xml_count} XML files, {str_count} EN/TH ZX strings, "
        f"{r8_count} @Keep/ProGuard targets verified."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

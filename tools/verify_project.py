"""Проверка проекта без Android SDK: XML, ссылки на ресурсы, R.* и binding.*.

Запуск:
    python tools/verify_project.py
"""
from __future__ import annotations

import re
import sys
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app"
MAIN = APP / "src" / "main"
RES = MAIN / "res"
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

errors: list[str] = []
warnings: list[str] = []


def fail(message: str) -> None:
    errors.append(message)


def warn(message: str) -> None:
    warnings.append(message)


def xml_files() -> list[Path]:
    return sorted(MAIN.rglob("*.xml"))


def parse_all() -> dict[Path, ElementTree.Element]:
    trees: dict[Path, ElementTree.Element] = {}
    for path in xml_files():
        try:
            trees[path] = ElementTree.parse(path).getroot()
        except ElementTree.ParseError as exc:
            fail(f"XML не парсится: {path.relative_to(ROOT)} -> {exc}")
    return trees


def collect_resources() -> dict[str, set[str]]:
    res: dict[str, set[str]] = {}

    def add(kind: str, name: str) -> None:
        res.setdefault(kind, set()).add(name)

    for folder in sorted(RES.iterdir()):
        if not folder.is_dir():
            continue
        kind = folder.name.split("-")[0]
        for path in folder.iterdir():
            if not path.is_file():
                continue
            if folder.name.startswith("values"):
                continue
            add(kind, path.stem)

    for values in sorted(RES.glob("values*/*.xml")):
        try:
            root = ElementTree.parse(values).getroot()
        except ElementTree.ParseError:
            continue
        for child in root:
            if not isinstance(child.tag, str):
                continue
            name = child.attrib.get("name")
            if name:
                add(child.tag, name)
        for child in root:
            if child.tag == "style" or child.tag == "string":
                continue
    return res


REF_RE = re.compile(r"@(string|color|drawable|layout|xml|mipmap|style|dimen|anim|menu|raw|font)/([A-Za-z0-9_.]+)")


def check_references(trees: dict[Path, ElementTree.Element], resources: dict[str, set[str]]) -> None:
    for path, root in trees.items():
        text = path.read_text(encoding="utf-8")
        for kind, name in REF_RE.findall(text):
            if name.startswith("android:"):
                continue
            if name in resources.get(kind, set()):
                continue
            # drawable и mipmap взаимозаменяемы в некоторых атрибутах
            if kind == "drawable" and name in resources.get("mipmap", set()):
                continue
            if kind == "mipmap" and name in resources.get("drawable", set()):
                continue
            if kind == "style":
                # стили Material Components / AppCompat приходят из библиотек
                warn(f"{path.relative_to(ROOT)}: стиль @style/{name} — из библиотеки")
                continue
            fail(f"{path.relative_to(ROOT)}: нет ресурса @{kind}/{name}")
        if root.tag == "manifest":
            for attr in ("icon", "roundIcon", "theme", "label"):
                value = root.attrib.get(f"{ANDROID_NS}{attr}")
                if value and value.startswith("@") and "/" in value:
                    kind, name = value[1:].split("/", 1)
                    if name not in resources.get(kind, set()):
                        fail(f"AndroidManifest.xml: нет ресурса {value}")


R_RE = re.compile(r"(?<![\w.])R\.([a-z]+)\.([A-Za-z0-9_]+)")

KOTLIN_DIR = MAIN / "java"


def check_kotlin(resources: dict[str, set[str]]) -> None:
    for path in sorted(KOTLIN_DIR.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        for kind, name in R_RE.findall(text):
            if kind == "id":
                continue
            if name not in resources.get(kind, set()):
                fail(f"{path.relative_to(ROOT)}: R.{kind}.{name} не найден")
        if text.count("{") != text.count("}"):
            fail(f"{path.relative_to(ROOT)}: несбалансированные фигурные скобки")
        if text.count("(") != text.count(")"):
            fail(f"{path.relative_to(ROOT)}: несбалансированные круглые скобки")
        if not text.startswith("package "):
            fail(f"{path.relative_to(ROOT)}: нет объявления package")


ID_RE = re.compile(r'android:id="@\+id/([A-Za-z0-9_]+)"')
BINDING_RE = re.compile(r"\bbinding\.([A-Za-z0-9_]+)")


def binding_name(layout: Path) -> str:
    return "".join(part.capitalize() for part in layout.stem.split("_")) + "Binding"


def check_bindings(trees: dict[Path, ElementTree.Element]) -> None:
    layouts = {}
    for path in sorted((RES / "layout").glob("*.xml")):
        ids = set(ID_RE.findall(path.read_text(encoding="utf-8")))
        if not ids:
            continue
        layouts[binding_name(path)] = ids

    for path in sorted(KOTLIN_DIR.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        used_class = set(re.findall(r"\b([A-Z][A-Za-z0-9]*Binding)\b", text))
        for binding in used_class:
            if binding == "ViewBinding":
                continue
            if binding not in layouts:
                fail(f"{path.relative_to(ROOT)}: используется {binding}, но layout не найден")
                continue
            for field in set(BINDING_RE.findall(text)):
                if field == "root":
                    continue
                if field not in layouts[binding]:
                    fail(
                        f"{path.relative_to(ROOT)}: binding.{field} отсутствует в "
                        f"{binding} (id: {sorted(layouts[binding])})"
                    )


def check_manifest_classes(trees: dict[Path, ElementTree.Element]) -> None:
    manifest = MAIN / "AndroidManifest.xml"
    if manifest not in trees:
        fail("AndroidManifest.xml не найден")
        return
    package = "com.oneclick.sms"
    for tag in ("activity", "receiver", "service"):
        for node in trees[manifest].iter(tag):
            name = node.attrib.get(f"{ANDROID_NS}name", "")
            if not name.startswith("."):
                continue
            kotlin_file = KOTLIN_DIR / package.replace(".", "/") / (name[1:] + ".kt")
            if not kotlin_file.exists():
                fail(f"AndroidManifest.xml: нет класса {name[1:]}")


def check_strings() -> None:
    strings_file = RES / "values" / "strings.xml"
    root = ElementTree.parse(strings_file).getroot()
    strings = {}
    for node in root.findall("string"):
        name = node.attrib["name"]
        strings[name] = node.text or ""
        if "&" in (node.text or ""):
            fail(f"strings.xml: неэкранированный & в {name}")
    for name, value in strings.items():
        args = set(re.findall(r"%(\d+)\$", value))
        if args and "formatted" not in str(value):
            pass
    # Проверяем, что аргументы в getString() соответствуют строке
    for path in sorted(KOTLIN_DIR.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        for call in re.finditer(r"getString\(\s*R\.string\.([A-Za-z0-9_]+)([^)]*)\)", text):
            name, rest = call.group(1), call.group(2)
            if name not in strings:
                continue
            expected = len(set(re.findall(r"%(\d+)\$", strings[name])))
            actual = 0 if rest.strip() in ("", ",") else rest.count(",")
            if rest.strip().startswith(","):
                actual = rest.count(",")
            if expected != actual:
                warn(
                    f"{path.relative_to(ROOT)}: getString(R.string.{name}) передаёт "
                    f"{actual} арг., в строке {expected}"
                )


def check_text_placeholders() -> None:
    strings = ElementTree.parse(RES / "values" / "strings.xml").getroot()
    for node in strings.findall("string"):
        value = node.text or ""
        for prefix in ("%1$d", "%2$d", "%1$s", "%2$s"):
            if value.count(prefix) > 1:
                warn(f"strings.xml: {node.attrib['name']} использует {prefix} несколько раз")


def main() -> int:
    trees = parse_all()
    resources = collect_resources()
    check_references(trees, resources)
    check_kotlin(resources)
    check_bindings(trees)
    check_manifest_classes(trees)
    check_strings()

    print(f"XML-файлов: {len(trees)}")
    print("Типы ресурсов: " + ", ".join(f"{k}:{len(v)}" for k, v in sorted(resources.items())))
    for warning in warnings:
        print("WARN:", warning)
    if errors:
        for error in errors:
            print("ERROR:", error)
        print(f"\nПроблем: {len(errors)}")
        return 1
    print("\nOK: ссылки, разметка и привязки согласованы")
    return 0


if __name__ == "__main__":
    sys.exit(main())

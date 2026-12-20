#!/usr/bin/env python3
"""Consistency checks for a standard Vassal module (.vmod file or unpacked folder).

Usage:  python3 check_module.py MODULE [--baseline OLD] [--min-vassal 3.8.0] [--agreed-vassal 3.8.4] [--json]

Exit code: 0 no errors, 1 errors found, 2 could not run (bad arguments, missing or unreadable file).

MODULE and OLD are each a .vmod file or an unpacked module folder. Text copies of setups (tools/vsav.py) are
looked for in setups/ beside an unpacked module, or in setups/ of the current folder for a .vmod.
Errors make the exit code 1. These checks prove the files are consistent, not that the module plays:
only running it in Vassal tests that. Python 3.8+, standard library only. Public domain.
"""
import argparse, html, io, lzma, os, re, sys, zipfile
import xml.etree.ElementTree as ET
from collections import Counter

SPLIT_RE = re.compile(r"[;,\t\\\"<>=|\n\r]")
IMG_EXT = (".png", ".gif", ".jpg", ".jpeg", ".svg")
PROTO_RE = re.compile(r"prototype;([^\t\\;]+)")
# Icons that ship inside Vassal itself, so a module need not carry them
BUILTIN = {"StepForward16.gif", "Undo16.gif", "camera.gif", "connect.gif", "counter.gif", "die.gif",
           "globe_selected.gif", "globe_unselected.gif", "overview.gif", "unmoved.gif", "moved.gif",
           "zoom.png", "zoomIn.gif", "zoomOut.gif", "flip.gif", "pencil.gif"}
RULES_VERSION = "3.1"   # the version of the rules this checker goes with
JUNK = ("__MACOSX/", ".git/", "Thumbs.db")
# the AI tooling lives beside module/, never inside the .vmod
TOOLING = {"AGENTS.md", "CLAUDE.md", "docs/vassal-ai-rules.md", "tools/check_module.py", "tools/vsav.py"}

class Module:
    def __init__(self, path):
        self.path = path
        if os.path.isdir(path):
            self.names = []
            for root, dirs, files in os.walk(path):
                dirs[:] = [d for d in dirs if d != ".git"]  # the repo itself is not part of the module
                for f in files:
                    self.names.append(os.path.relpath(os.path.join(root, f), path).replace(os.sep, "/"))
            self._read = lambda n: open(os.path.join(path, n), "rb").read()
            self.is_zip = False
        else:
            z = zipfile.ZipFile(path)
            self.names = [n for n in z.namelist() if not n.endswith("/")]
            self._read = z.read
            self.is_zip = True
        self.build = "buildFile.xml" if "buildFile.xml" in self.names else ("buildFile" if "buildFile" in self.names else None)

    def read(self, name):
        return self._read(name)

def version_tuple(v):
    """Natural sort key: 1.10 > 1.9, 2.0c > 2.0b, 1.6-a04 > 1.6-a03."""
    return tuple((0, int(x), "") if x.isdigit() else (1, 0, x.lower()) for x in re.findall(r"\d+|[A-Za-z]+", v or ""))

def saved_game(raw):
    """A .vsav's savedGame entry as text: XZ-compressed (Vassal 3.8 and later) or obfuscated (earlier:
    !VCSK, a key byte, each byte XOR key, in hex)."""
    if raw.startswith(b"\xfd7zXZ\x00"):
        return lzma.decompress(raw).decode("utf-8")
    if raw.startswith(b"!VCSK"):
        body = raw[5:].strip()
        key = int(body[:2], 16)
        raw = bytes(int(body[i:i + 2], 16) ^ key for i in range(2, len(body), 2))
    return raw.decode("utf-8")

def tags(root):
    return {el.tag for el in root.iter()}

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("module")
    ap.add_argument("--baseline", help="the last good build or the module as found, to compare against")
    ap.add_argument("--min-vassal", help="the oldest Vassal version players may use, e.g. 3.8.0")
    ap.add_argument("--agreed-vassal", help="the Vassal version everyone saves this module with, e.g. 3.8.4")
    ap.add_argument("--json", action="store_true", help="print the results as JSON (for a hand-back or a CI step)")
    a = ap.parse_args()
    errors, warns, info = [], [], []
    try:
        m = Module(a.module)
        base = Module(a.baseline) if a.baseline else None
        if base is not None and not base.build:
            raise OSError(f"no buildFile in the baseline {a.baseline}")
        base_root = ET.fromstring(base.read(base.build)) if base else None
    except (OSError, zipfile.BadZipFile, ET.ParseError) as e:
        print(f"cannot read the module: {e}", file=sys.stderr)
        return 2

    # Shape
    if not m.build:
        print("ERROR: no buildFile.xml (or old-style buildFile) at the top level. Was the folder zipped instead of its contents?")
        return 1
    if "moduledata" not in m.names:
        errors.append("no moduledata at the top level")
    junk = [n for n in m.names if any(n.startswith(j) or ("/" + j) in "/" + n for j in JUNK)
            or os.path.basename(n).startswith(".") or n in TOOLING or n.startswith(("builds/", "setups/"))]
    if junk:
        old_junk = base is not None and all(n in base.names for n in junk)
        (warns if old_junk else errors).append(f"stray files in the module{' (already in the baseline)' if old_junk else ''}: "
                                               f"{', '.join(junk[:5])}{' ...' if len(junk) > 5 else ''}")

    if "AI/AI-NOTES.md" not in m.names:
        warns.append("no AI/AI-NOTES.md in the module (full rules, section 2)")
    else:
        notes = m.read("AI/AI-NOTES.md").decode("utf-8", "replace")
        rv = re.search(r"^\s*Rules version:\s*(\S+)", notes, re.M)
        if not rv:
            warns.append("AI/AI-NOTES.md has no 'Rules version:' line (full rules, section 2)")
        elif version_tuple(rv.group(1)) < version_tuple(RULES_VERSION):
            info.append(f"built under rules {rv.group(1)}; this checker is for rules {RULES_VERSION}: read the current rules before maintenance")

    # 1. XML well-formed
    try:
        root = ET.fromstring(m.read(m.build))
    except ET.ParseError as e:
        print(f"ERROR: {m.build} is not well-formed XML: {e}")
        return 1
    md = None
    if "moduledata" in m.names:
        try:
            md = ET.fromstring(m.read("moduledata"))
        except ET.ParseError as e:
            errors.append(f"moduledata is not well-formed XML: {e}")
    text = html.unescape(m.read(m.build).decode("utf-8", "replace"))


    # 2. Custom code: anything outside VASSAL.* must be listed in AI/custom-code.txt
    allowed = []
    if "AI/custom-code.txt" in m.names:
        for line in m.read("AI/custom-code.txt").decode("utf-8", "replace").splitlines():
            name = line.split("#", 1)[0].strip()  # "name  # why, who, when"; a jar path may hold spaces
            if name and not name.endswith(".jar"):
                name = name.split()[0]
            if name:
                allowed.append(name)
    def listed(cls):
        return any(cls == x or cls.startswith(re.sub(r"\.?\*$", "", x) + ".") for x in allowed)
    def class_of(path):  # foo/Bar.class and its inner class foo/Bar$1.class -> foo.Bar
        return path[:-len(".class")].split("$")[0].replace("/", ".") if path.endswith(".class") else path
    odd = {t for t in tags(root) if "." in t and not t.startswith("VASSAL.")}
    code = [n for n in m.names if n.endswith((".class", ".jar"))]
    if allowed:
        bad = sorted(t for t in odd if not listed(t)) + sorted(n for n in code if n.endswith(".class") and not listed(class_of(n)))
        jars = [n for n in code if n.endswith(".jar") and not listed(n)]
        if bad or jars:
            errors.append(f"custom code not in AI/custom-code.txt: {', '.join((bad + jars)[:10])}")
        if odd or code:
            info.append(f"authorised custom code: {len(odd)} component(s), {len(code)} code file(s)")
        srcs = {n[:-len(".java")] for n in m.names if n.endswith(".java")}
        nosrc = [n for n in code if n.endswith(".class") and "$" not in n and n[:-len(".class")] not in srcs]
        if nosrc:
            warns.append(f"{len(nosrc)} class(es) without their .java source beside them, e.g. {nosrc[0]}")
    else:
        if base_root is not None:
            new_odd = odd - tags(base_root)
            if new_odd:
                errors.append(f"new non-Vassal components (custom code?): {', '.join(sorted(new_odd))}")
            elif odd:
                info.append(f"non-Vassal components already in the baseline: {', '.join(sorted(odd))}")
        elif odd:
            errors.append(f"non-Vassal components (custom code?): {', '.join(sorted(odd))}")
        if code:
            msg = f"compiled code in the module: {len(code)} file(s), e.g. {code[0]}"
            if base and all(n in base.names for n in code):
                info.append(msg + " (already in the baseline)")
            else:
                errors.append(msg)
        if odd or code:
            warns.append("custom code with no AI/custom-code.txt: if it is authorised, list it there (full rules, section 1)")

    # 3. Images
    have = {n[len("images/"):] for n in m.names if n.startswith("images/")}
    def image_names(xml_text):
        names = set()
        for tok in SPLIT_RE.split(xml_text):
            tok = tok.strip()
            if tok.lower().endswith(IMG_EXT):
                names.add(tok[len("/images/"):] if tok.startswith("/images/") else tok.split("/")[-1] if tok.startswith("images/") else tok)
        return names
    used = image_names(text)
    def found(u, pool=have):
        # Vassal also finds a name with ".gif" added (old modules); a leading escape letter may stick to a name
        return any(c in pool or os.path.basename(c) in pool for c in (u, u + ".gif", u[1:]))
    used = {u for u in used if len(u) <= 120 and u not in BUILTIN}
    missing = sorted(u for u in used if not found(u))
    if base is not None:
        base_have = {n[len("images/"):] for n in base.names if n.startswith("images/")}
        base_used = image_names(html.unescape(base.read(base.build).decode("utf-8", "replace")))
        base_missing = {u for u in base_used if not found(u, base_have)}
        newly = [u for u in missing if u not in base_missing]   # missing now, but not missing in the baseline
        old_missing = [u for u in missing if u in base_missing]
    else:
        newly, old_missing = [], missing
    if newly:
        errors.append(f"{len(newly)} image(s) used but not in images/ (new since the baseline): {', '.join(newly[:10])}")
    if old_missing:
        warns.append(f"{len(old_missing)} image name(s) not found in images/: {', '.join(old_missing[:30])}{' ...' if len(old_missing) > 30 else ''}")
    low = {h.lower(): h for h in have}
    for u in missing:
        if u.lower() in low:
            errors.append(f"image letter case differs: used '{u}', file is '{low[u.lower()]}'")
    used_all = used | {u + ".gif" for u in used} | {u[1:] for u in used}
    unused = sorted(h for h in have if h not in used_all and os.path.basename(h) not in used_all)
    if unused:
        info.append(f"{len(unused)} image(s) in images/ not named in {m.build} (may be unused; don't delete without asking): {', '.join(unused[:5])}{' ...' if len(unused) > 5 else ''}")

    # 4. Prototypes
    defined = Counter(el.get("name") for el in root.iter() if el.tag.endswith("PrototypeDefinition"))
    dup = [n for n, c in defined.items() if c > 1]
    if dup:
        errors.append(f"prototypes defined more than once: {', '.join(dup)}")
    refs = set(PROTO_RE.findall(text))
    undefined = sorted(r for r in refs if r not in defined and "$" not in r)
    if undefined:
        warns.append(f"prototypes used but not defined: {', '.join(undefined)}")

    # 5. Piece ids
    gpids = Counter(el.get("gpid") for el in root.iter() if el.get("gpid") not in (None, ""))
    dups = [g for g, c in gpids.items() if c > 1]
    if dups:
        errors.append(f"{len(dups)} gpid(s) used by more than one piece slot: {', '.join(dups[:10])}")
    nxt = root.get("nextPieceSlotId")
    if nxt and gpids:
        try:
            hi = max(int(g) for g in gpids if g.isdigit())
            if int(nxt) <= hi:
                errors.append(f"nextPieceSlotId {nxt} is not above the highest gpid {hi}")
        except ValueError:
            pass
    if base_root is not None:
        old = {el.get("gpid"): el.get("entryName") for el in base_root.iter() if el.get("gpid")}
        new = {el.get("gpid"): el.get("entryName") for el in root.iter() if el.get("gpid")}
        gone = [g for g in old if g not in new]
        if gone:
            warns.append(f"{len(gone)} piece id(s) from the baseline are gone (deleted or renumbered?), e.g. {gone[0]} '{old[gone[0]]}'")

    # 6. Setups: present, readable, in line with the module, text copies current (full rules, section 4)
    def piece_defs(r):
        return sorted(ET.tostring(el, encoding="unicode") for el in r.iter()
                      if el.tag.endswith("PieceSlot") or el.tag.endswith("PrototypeDefinition"))
    pieces_changed = base_root is not None and piece_defs(root) != piece_defs(base_root)
    # text copies of setups: setups/ beside an unpacked module, or in the current folder (the repository's top) for a .vmod
    text_dir = os.path.join(os.path.dirname(os.path.abspath(a.module)), "setups") if not m.is_zip else os.path.abspath("setups")
    for el in root.iter():
        if el.tag.endswith("PredefinedSetup") and el.get("file") and el.get("useFile", "true") == "true":
            f, name = el.get("file"), el.get("name")
            if f not in m.names:
                errors.append(f"pre-defined setup '{name}' names a file not in the module: {f}")
                continue
            raw = m.read(f)
            try:
                with zipfile.ZipFile(io.BytesIO(raw)) as z:
                    game = saved_game(z.read("savedGame"))
                    smd = ET.fromstring(z.read("moduledata")) if "moduledata" in z.namelist() else None
            except (zipfile.BadZipFile, KeyError, ValueError, UnicodeDecodeError, ET.ParseError, lzma.LZMAError) as ex:
                errors.append(f"pre-defined setup '{name}' ({f}) can't be read as a Vassal saved game: {ex}")
                continue
            sv = smd.findtext("version") if smd is not None else None
            if sv and version_tuple(sv) < version_tuple(root.get("version")):
                same = base is not None and f in base.names and base.read(f) == raw
                if pieces_changed and same:
                    warns.append(f"pieces or prototypes changed but setup '{name}' was not refreshed (saved with module {sv}): "
                                 "Refresh Predefined Setups, then check it")
                else:
                    info.append(f"setup '{name}' was saved with module {sv}")
            copy = os.path.join(text_dir, f + ".txt") if text_dir else None
            if copy and os.path.isfile(copy):
                with open(copy, encoding="utf-8", newline="") as t:
                    if t.read().replace("\x1b\n", "\x1b") != game:
                        errors.append(f"setups/{f}.txt does not match {f}: decode the setup again (tools/vsav.py)")

    for el in root.iter():  # help files kept in the module (web links and Vassal's own pages are not)
        for attr in ("pdfFile", "logfile"):
            if el.tag.startswith("VASSAL.build.module.documentation.") and el.get(attr) and el.get(attr) not in m.names:
                errors.append(f"help file '{el.get('title') or el.get('name')}' names a file not in the module: {el.get(attr)}")
        if el.tag.endswith("documentation.HelpFile") and el.get("fileType") == "archive" and (el.get("fileName") or "").lstrip("/") not in m.names:
            warns.append(f"help file '{el.get('title')}' names a file not found in the module: {el.get('fileName')}")

    # 7. Versions
    v_build = root.get("version")
    v_md = md.findtext("version") if md is not None else None
    if md is not None and v_build != v_md:
        errors.append(f"module version differs: {m.build} says {v_build}, moduledata says {v_md}")
    vv = root.get("VassalVersion") or (md.findtext("VassalVersion") if md is not None else None)
    info.append(f"module version {v_build}; last saved by Vassal {vv}")
    if a.agreed_vassal and vv and vv != a.agreed_vassal:
        warns.append(f"last saved by Vassal {vv}, not the agreed version {a.agreed_vassal}")
    if a.min_vassal and vv and not a.agreed_vassal and version_tuple(vv) > version_tuple(a.min_vassal):
        warns.append(f"last saved by Vassal {vv}, newer than the stated minimum {a.min_vassal}: check nothing newer was used")
    if base_root is not None:
        bvv = base_root.get("VassalVersion")
        if vv and bvv and vv != bvv:
            warns.append(f"saved by a different Vassal than the baseline ({bvv} -> {vv}): was that the agreed version?")
        bv = base_root.get("version")
        if version_tuple(v_build) <= version_tuple(bv):
            errors.append(f"module version {v_build} is not higher than the baseline's {bv}")

    # Help > Report an issue: one top-level HTML Help File opening a web address (full rules, section 11)
    report = [el for el in root.iter() if el.tag == "VASSAL.build.module.documentation.BrowserHelpFile"
              and "report an issue" in (el.get("title") or "").lower()]
    if not report:
        warns.append("no Help > Report an issue item (full rules, section 11)")
    elif len(report) > 1:
        warns.append(f"{len(report)} Report an issue items in the Help menu; keep one")
    else:
        page = report[0].get("startingPage") or ""
        if "http" not in page:
            warns.append("Report an issue does not open a web address")
        elif "ModuleVersion" not in page:
            info.append("Report an issue link does not carry the module version (ModuleVersion)")

    # 11. Reports (map move formats only; Report Actions need a person's judgment)
    for el in root.iter():
        if el.tag in ("VASSAL.build.module.Map", "VASSAL.build.module.PrivateMap", "VASSAL.build.module.PlayerHand"):
            blank = [w for w, k in (("within it", "moveWithinFormat"), ("to it", "moveToFormat")) if el.get(k) is not None and not el.get(k).strip()]
            if blank:
                warns.append(f"map '{el.get('mapName')}' has an empty report format for moves {' and '.join(blank)}")

    if a.json:
        import json
        print(json.dumps({"module": a.module, "ok": not errors, "errors": errors, "warnings": warns, "info": info}, indent=2))
        return 1 if errors else 0
    for label, items in (("ERROR", errors), ("WARNING", warns), ("info", info)):
        for i in items:
            print(f"{label}: {i}")
    print(f"{'FAILED' if errors else 'OK'}: {len(errors)} error(s), {len(warns)} warning(s)")
    return 1 if errors else 0

if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, zipfile.BadZipFile, KeyError, UnicodeError) as e:  # e.g. a damaged zip entry
        print(f"cannot read the module: {e}", file=sys.stderr)
        sys.exit(2)

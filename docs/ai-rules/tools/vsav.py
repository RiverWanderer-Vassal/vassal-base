#!/usr/bin/env python3
"""Read and write the game inside a Vassal saved game or pre-defined setup (.vsav), so a change to it is a
text diff a person can examine and revert.

Usage:
  python3 vsav.py decode GAME.vsav [-o GAME.txt]   the game as text (stdout without -o)
  python3 vsav.py encode GAME.txt --into GAME.vsav put the edited text back into GAME.vsav (a copy is kept
                                                   as GAME.vsav.bak unless --no-backup)
  python3 vsav.py check GAME.vsav [GAME.txt]       decode and re-encode gives the same bytes; with GAME.txt,
                                                   the text copy matches the save

A .vsav is a zip. Its `savedGame` entry is the game: commands joined by the ESC character, which
Vassal 3.8 and later compress with XZ, and earlier versions obfuscate (`!VCSK`, a key byte, then each byte
XOR the key, in hex). `encode` writes the same form the save already has. The text form keeps every
character as it is and adds a line break after each ESC, so a change shows as a changed line. `encode`
keeps the other zip entries (moduledata, savedata) as they were: open and save the game in Vassal to
restamp them. Exit code: 0 OK, 1 a check failed, 2 could not run. Python 3.8+, standard library only.
Public domain.
"""
import argparse, lzma, os, shutil, sys, tempfile, zipfile

HEADER = b"!VCSK"
SEP, SHOWN = "\x1b", "\x1b\n"

XZ = b"\xfd7zXZ\x00"

def decode_bytes(raw):
    """savedGame bytes -> (text, form): "xz" (Vassal 3.8 and later), "obfuscated" (earlier) or "plain"."""
    if raw.startswith(XZ):
        return lzma.decompress(raw).decode("utf-8"), "xz"
    if raw.startswith(HEADER):
        body = raw[len(HEADER):].strip()
        key = int(body[:2], 16)
        data = bytes(int(body[i:i + 2], 16) ^ key for i in range(2, len(body), 2))
        return data.decode("utf-8"), ("obfuscated", key)
    return raw.decode("utf-8"), "plain"

def encode_bytes(text, form):
    """The reverse of decode_bytes, in the same form as the save it came from."""
    data = text.encode("utf-8")
    if form == "xz":
        return lzma.compress(data, format=lzma.FORMAT_XZ, check=lzma.CHECK_CRC64)
    if form == "plain":
        return data
    key = form[1]
    return HEADER + ("%02x" % key).encode() + "".join("%02x" % (b ^ key) for b in data).encode()

def to_text(game):
    return game.replace(SEP, SHOWN)

def from_text(text):
    return text.replace(SHOWN, SEP)

def read_game(path):
    with zipfile.ZipFile(path) as z:
        if "savedGame" not in z.namelist():
            raise ValueError(f"{path}: no savedGame entry (not a Vassal saved game?)")
        raw = z.read("savedGame")
    game, key = decode_bytes(raw)
    return raw, game, key

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    d = sub.add_parser("decode"); d.add_argument("vsav"); d.add_argument("-o", "--out")
    e = sub.add_parser("encode"); e.add_argument("text"); e.add_argument("--into", required=True)
    e.add_argument("--no-backup", action="store_true")
    c = sub.add_parser("check"); c.add_argument("vsav"); c.add_argument("text", nargs="?")
    a = ap.parse_args()
    try:
        if a.cmd == "decode":
            _, game, _ = read_game(a.vsav)
            out = to_text(game)
            if a.out:
                with open(a.out, "w", encoding="utf-8", newline="") as f:
                    f.write(out)
            else:
                sys.stdout.write(out)
            return 0
        if a.cmd == "check":
            raw, game, form = read_game(a.vsav)
            ok = True
            if decode_bytes(encode_bytes(game, form))[0] != game or (form != "xz" and encode_bytes(game, form) not in (raw, raw.strip())):
                print(f"{a.vsav}: decoding and re-encoding does not give the same bytes; don't edit it with this tool")
                ok = False
            if a.text:
                with open(a.text, encoding="utf-8", newline="") as f:
                    if from_text(f.read()) != game:
                        print(f"{a.text} does not match {a.vsav}: decode it again, or encode it into the save")
                        ok = False
            if ok:
                print(f"{a.vsav}: OK")
            return 0 if ok else 1
        # encode
        raw, _, key = read_game(a.into)
        with open(a.text, encoding="utf-8", newline="") as f:
            game = from_text(f.read())
        new = encode_bytes(game, key)
        if not a.no_backup:
            shutil.copy2(a.into, a.into + ".bak")
        fd, tmp = tempfile.mkstemp(suffix=".vsav", dir=os.path.dirname(os.path.abspath(a.into)))
        os.close(fd)
        with zipfile.ZipFile(a.into) as src, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as dst:
            for info in src.infolist():   # same entries, same order; only savedGame changes
                dst.writestr(info, new if info.filename == "savedGame" else src.read(info.filename))
        if read_game(tmp)[1] != game:
            os.remove(tmp)
            print("the written save does not read back the same; nothing changed")
            return 1
        os.replace(tmp, a.into)
        print(f"{a.into}: savedGame replaced ({len(game)} characters). Open it in Vassal to check it.")
        return 0
    except (OSError, ValueError, zipfile.BadZipFile, UnicodeDecodeError, lzma.LZMAError) as ex:
        print(f"could not run: {ex}")
        return 2

if __name__ == "__main__":
    sys.exit(main())

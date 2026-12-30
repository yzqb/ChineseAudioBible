import hashlib
import json
import re
import subprocess
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

AUDIO_ROOT = Path(r"C:\Users\zyy\Desktop\有声圣经")
BASE_DIR = Path(__file__).resolve().parent
OUT_DIR = BASE_DIR / "output"
OUT_DIR.mkdir(parents=True, exist_ok=True)

OT_ZIP = OUT_DIR / "audio-ot.zip"
NT_ZIP = OUT_DIR / "audio-nt.zip"
MANIFEST_JSON = OUT_DIR / "audio-manifest.json"

CHAPTER_RE = re.compile(r"第(\d+)[章篇]\.mp3$")


def probe_duration_ms(mp3_path: Path) -> int:
    out = subprocess.check_output(
        [
            "ffprobe", "-v", "error",
            "-show_entries", "format=duration",
            "-of", "default=noprint_wrappers=1:nokey=1",
            str(mp3_path),
        ],
        text=True,
    ).strip()
    return int(round(float(out) * 1000))


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        while True:
            chunk = f.read(1024 * 1024)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def collect_mp3s():
    items = []
    book_id = 0
    for testament_dir, testament_code in [("旧约", "OT"), ("新约", "NT")]:
        t_path = AUDIO_ROOT / testament_dir
        book_dirs = sorted([d for d in t_path.iterdir() if d.is_dir()], key=lambda p: p.name)
        for b_dir in book_dirs:
            book_id += 1
            mp3s = []
            for f in b_dir.iterdir():
                if f.is_file() and f.suffix.lower() == ".mp3":
                    m = CHAPTER_RE.search(f.name)
                    if not m:
                        raise ValueError(f"Unexpected mp3 name: {f}")
                    mp3s.append((int(m.group(1)), f))
            mp3s.sort(key=lambda x: x[0])
            assert mp3s and mp3s[0][0] == 1 and mp3s[-1][0] == len(mp3s), f"Chapter gap in {b_dir}"
            for ch_num, f in mp3s:
                audio_file = f"{book_id:02d}_{ch_num:03d}.mp3"
                items.append({
                    "book_id": book_id,
                    "chapter": ch_num,
                    "testament": testament_code,
                    "audio_file": audio_file,
                    "src_path": str(f),
                    "size_bytes": f.stat().st_size,
                })
    assert book_id == 66, f"Expected 66 books, got {book_id}"
    assert len(items) == 1189, f"Expected 1189 mp3s, got {len(items)}"
    return items


def pack_zip(items: list[dict], zip_path: Path) -> dict:
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_STORED) as zf:
        for it in items:
            zf.write(it["src_path"], arcname=it["audio_file"])
    size_bytes = zip_path.stat().st_size
    sha256 = sha256_file(zip_path)
    return {
        "filename": zip_path.name,
        "file_count": len(items),
        "size_bytes": size_bytes,
        "size_mb": round(size_bytes / (1024 * 1024), 2),
        "sha256": sha256,
    }


def main():
    print("Scanning audio files...")
    items = collect_mp3s()

    print("Probing exact durations for 1,189 MP3s with ffprobe (8 threads)...")
    with ThreadPoolExecutor(max_workers=8) as ex:
        durations = list(ex.map(lambda it: probe_duration_ms(Path(it["src_path"])), items))
    for it, dur in zip(items, durations):
        it["duration_ms"] = dur

    total_hours = sum(durations) / 1000.0 / 3600.0
    print(f"Total audio duration: {total_hours:.2f} hours ({len(items)} files)")

    ot_items = [it for it in items if it["testament"] == "OT"]
    nt_items = [it for it in items if it["testament"] == "NT"]
    assert len(ot_items) == 929 and len(nt_items) == 260

    print(f"Packing {OT_ZIP.name} (ZIP_STORED, {len(ot_items)} files)...")
    ot_info = pack_zip(ot_items, OT_ZIP)
    print(f"  -> {ot_info['size_mb']} MB | sha256={ot_info['sha256'][:16]}...")

    print(f"Packing {NT_ZIP.name} (ZIP_STORED, {len(nt_items)} files)...")
    nt_info = pack_zip(nt_items, NT_ZIP)
    print(f"  -> {nt_info['size_mb']} MB | sha256={nt_info['sha256'][:16]}...")

    manifest = {
        "version": 1,
        "total_chapters": len(items),
        "total_duration_hours": round(total_hours, 2),
        "packs": {
            "OT": ot_info,
            "NT": nt_info,
        },
        "chapters": items,
    }
    MANIFEST_JSON.write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Saved manifest: {MANIFEST_JSON}")


if __name__ == "__main__":
    main()

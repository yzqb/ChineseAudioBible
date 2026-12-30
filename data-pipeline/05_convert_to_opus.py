import concurrent.futures
import hashlib
import json
import os
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

ROOT = Path(r"C:\Users\zyy\.gemini\antigravity\scratch\chinese-audio-bible")
PIPELINE_OUT = ROOT / "data-pipeline" / "output"
OT_MP3_ZIP = PIPELINE_OUT / "audio-ot.zip"
NT_MP3_ZIP = PIPELINE_OUT / "audio-nt.zip"
AUDIO_REPO_DIR = ROOT / "audio"
OT_OPUS_ZIP = PIPELINE_OUT / "audio-ot-opus.zip"
NT_OPUS_ZIP = PIPELINE_OUT / "audio-nt-opus.zip"
SUMMARY_JSON = PIPELINE_OUT / "opus_pack_summary.json"

FFMPEG = r"C:\Portable\FFmpeg\bin\ffmpeg.exe"
FFPROBE = r"C:\Portable\FFmpeg\bin\ffprobe.exe"

BITRATE = "16k"


def probe_duration(path: Path) -> float:
    out = subprocess.check_output(
        [
            FFPROBE,
            "-v",
            "error",
            "-show_entries",
            "format=duration",
            "-of",
            "default=noprint_wrappers=1:nokey=1",
            str(path),
        ],
        text=True,
    ).strip()
    return float(out)


def convert_one(task: tuple[Path, Path, str]) -> tuple[str, int, float, float]:
    mp3_path, opus_path, stem = task
    subprocess.check_call(
        [
            FFMPEG,
            "-y",
            "-v",
            "error",
            "-i",
            str(mp3_path),
            "-c:a",
            "libopus",
            "-b:a",
            BITRATE,
            "-vbr",
            "on",
            "-application",
            "voip",
            str(opus_path),
        ]
    )
    size = opus_path.stat().st_size
    if size <= 1024:
        raise RuntimeError(f"Output too small: {opus_path} ({size} bytes)")
    with open(opus_path, "rb") as f:
        magic = f.read(4)
    if magic != b"OggS":
        raise RuntimeError(f"Invalid Ogg/Opus header for {opus_path}: {magic!r}")
    mp3_dur = probe_duration(mp3_path)
    opus_dur = probe_duration(opus_path)
    drift_ms = abs(opus_dur - mp3_dur) * 1000.0
    return stem, size, opus_dur, drift_ms


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while True:
            chunk = f.read(1024 * 1024)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def pack_stored_zip(files: list[Path], out_zip: Path) -> tuple[int, str]:
    tmp_zip = out_zip.with_suffix(".zip.tmp")
    with zipfile.ZipFile(tmp_zip, "w", compression=zipfile.ZIP_STORED) as zf:
        for f in sorted(files, key=lambda p: p.name):
            zf.write(f, arcname=f.name)
    if out_zip.exists():
        out_zip.unlink()
    tmp_zip.rename(out_zip)
    return out_zip.stat().st_size, sha256_file(out_zip)


def main() -> None:
    t0 = time.time()
    AUDIO_REPO_DIR.mkdir(parents=True, exist_ok=True)
    # Clean any stale files in audio/
    for old in AUDIO_REPO_DIR.rglob("*.opus"):
        old.unlink()

    with tempfile.TemporaryDirectory(prefix="bible_mp3_extract_") as tmp_str:
        tmp_dir = Path(tmp_str)
        tasks: list[tuple[Path, Path, str]] = []
        for zip_path in (OT_MP3_ZIP, NT_MP3_ZIP):
            with zipfile.ZipFile(zip_path, "r") as zf:
                for name in sorted(zf.namelist()):
                    if not name.endswith(".mp3"):
                        continue
                    extracted = Path(zf.extract(name, tmp_dir))
                    stem = Path(name).stem
                    book_str = stem.split("_")[0]
                    sub = "ot" if int(book_str) <= 39 else "nt"
                    dest_dir = AUDIO_REPO_DIR / sub / book_str
                    dest_dir.mkdir(parents=True, exist_ok=True)
                    opus_path = dest_dir / f"{stem}.opus"
                    tasks.append((extracted, opus_path, stem))

        total = len(tasks)
        print(f"Extracted {total} MP3 files. Starting parallel Opus {BITRATE} conversion...", flush=True)
        assert total == 1189, f"Expected 1189 chapters, found {total}"

        workers = max(4, min(16, os.cpu_count() or 8))
        max_drift_ms = 0.0
        max_drift_stem = ""
        total_opus_bytes = 0
        done = 0

        with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as ex:
            futures = [ex.submit(convert_one, t) for t in tasks]
            for fut in concurrent.futures.as_completed(futures):
                stem, sz, _dur, drift_ms = fut.result()
                total_opus_bytes += sz
                if drift_ms > max_drift_ms:
                    max_drift_ms = drift_ms
                    max_drift_stem = stem
                done += 1
                if done % 200 == 0 or done == total:
                    elapsed = time.time() - t0
                    print(
                        f"Progress: {done}/{total} ({total_opus_bytes / (1024*1024):.1f} MB, "
                        f"max drift={max_drift_ms:.1f}ms @ {max_drift_stem}, {elapsed:.1f}s)",
                        flush=True,
                    )

    all_opus = sorted(AUDIO_REPO_DIR.rglob("*.opus"))
    assert len(all_opus) == 1189, f"Expected 1189 opus files, got {len(all_opus)}"
    ot_files = [f for f in all_opus if 1 <= int(f.stem.split("_")[0]) <= 39]
    nt_files = [f for f in all_opus if 40 <= int(f.stem.split("_")[0]) <= 66]
    assert len(ot_files) == 929, f"Expected 929 OT files, got {len(ot_files)}"
    assert len(nt_files) == 260, f"Expected 260 NT files, got {len(nt_files)}"
    assert max_drift_ms < 100.0, f"Duration drift too high: {max_drift_ms:.1f}ms on {max_drift_stem}"

    print("Packing ZIP_STORED offline packs...", flush=True)
    ot_size, ot_sha = pack_stored_zip(ot_files, OT_OPUS_ZIP)
    nt_size, nt_sha = pack_stored_zip(nt_files, NT_OPUS_ZIP)

    summary = {
        "bitrate": BITRATE,
        "total_files": len(all_opus),
        "total_opus_bytes": total_opus_bytes,
        "max_duration_drift_ms": round(max_drift_ms, 2),
        "max_drift_chapter": max_drift_stem,
        "ot": {
            "file_name": OT_OPUS_ZIP.name,
            "file_count": len(ot_files),
            "size_bytes": ot_size,
            "size_mb": round(ot_size / (1024 * 1024), 2),
            "sha256": ot_sha,
        },
        "nt": {
            "file_name": NT_OPUS_ZIP.name,
            "file_count": len(nt_files),
            "size_bytes": nt_size,
            "size_mb": round(nt_size / (1024 * 1024), 2),
            "sha256": nt_sha,
        },
        "elapsed_sec": round(time.time() - t0, 1),
    }
    SUMMARY_JSON.write_text(json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(summary, indent=2, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()

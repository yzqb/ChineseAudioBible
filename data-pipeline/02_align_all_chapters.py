import argparse
import json
import re
import subprocess
import time
from pathlib import Path

from pypinyin import Style, lazy_pinyin
from funasr import AutoModel

HAS_NUMBA = False

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "data"
OUT_DIR = BASE_DIR / "output"
CORPUS_JSON = DATA_DIR / "usfm_corpus.json"
MANIFEST_JSON = OUT_DIR / "audio-manifest.json"
ALIGNED_JSONL = DATA_DIR / "aligned_chapters.jsonl"
SMOKE_JSONL = DATA_DIR / "smoke_aligned.jsonl"
TMP_WAV = DATA_DIR / "tmp_current.wav"

CJK_RE = re.compile(r"[\u4e00-\u9fff]")


def mp3_to_wav16k(mp3_path: str, wav_path: Path):
    cmd = [
        "ffmpeg", "-y", "-loglevel", "error",
        "-i", mp3_path,
        "-ar", "16000", "-ac", "1",
        str(wav_path),
    ]
    subprocess.run(cmd, check=True)


def parse_asr_tokens(raw_text: str, timestamps: list):
    tokens = raw_text.strip().split()
    pairs = []
    if len(tokens) == len(timestamps):
        for tok, ts in zip(tokens, timestamps):
            cjk = CJK_RE.findall(tok)
            if len(cjk) == 1:
                pairs.append((cjk[0], int(ts[0]), int(ts[1])))
            elif len(cjk) > 1:
                s, e = int(ts[0]), int(ts[1])
                step = (e - s) / len(cjk)
                for idx, ch in enumerate(cjk):
                    pairs.append((ch, int(s + idx * step), int(s + (idx + 1) * step)))
    else:
        cjk_all = CJK_RE.findall(raw_text)
        n = min(len(cjk_all), len(timestamps))
        for idx in range(n):
            pairs.append((cjk_all[idx], int(timestamps[idx][0]), int(timestamps[idx][1])))
    return pairs


def to_pinyin_list(chars: list[str]) -> list[str]:
    return [(lazy_pinyin(ch, style=Style.NORMAL)[0] if ch else "") for ch in chars]


def _dp_impl(rc_ids, ac_ids, rp_ids, ap_ids):
    M = len(rc_ids)
    N = len(ac_ids)
    GAP = -2
    MATCH_EXACT = 3
    MATCH_PY = 2
    MISMATCH = -2

    bt = [bytearray(N + 1) for _ in range(M + 1)]
    prev = [0] * (N + 1)

    for i in range(1, M + 1):
        rc = rc_ids[i - 1]
        rp = rp_ids[i - 1]
        curr = [0] * (N + 1)
        curr[0] = i * GAP
        bt_row = bt[i]
        bt_row[0] = 1
        for j in range(1, N + 1):
            if rc == ac_ids[j - 1]:
                score = MATCH_EXACT
            elif rp == ap_ids[j - 1]:
                score = MATCH_PY
            else:
                score = MISMATCH

            d_val = prev[j - 1] + score
            u_val = prev[j] + GAP
            l_val = curr[j - 1] + GAP

            if d_val >= u_val and d_val >= l_val:
                curr[j] = d_val
                bt_row[j] = 0
            elif u_val >= l_val:
                curr[j] = u_val
                bt_row[j] = 1
            else:
                curr[j] = l_val
                bt_row[j] = 2
        prev = curr

    best_j = 0
    best_score = prev[0]
    for j in range(1, N + 1):
        if prev[j] > best_score:
            best_score = prev[j]
            best_j = j

    ref_to_asr = [None] * M
    i = M
    j = best_j
    while i > 0:
        move = bt[i][j]
        if move == 0:
            ref_to_asr[i - 1] = j - 1
            i -= 1
            j -= 1
        elif move == 1:
            ref_to_asr[i - 1] = None
            i -= 1
        else:
            j -= 1
    return ref_to_asr


def semi_global_align(ref_chars: list[str], asr_chars: list[str]):
    if not ref_chars or not asr_chars:
        return [None] * len(ref_chars), [], []

    ref_py = to_pinyin_list(ref_chars)
    asr_py = to_pinyin_list(asr_chars)

    vocab = {}
    def encode(seq):
        out = []
        for s in seq:
            v = vocab.get(s)
            if v is None:
                v = len(vocab)
                vocab[s] = v
            out.append(v)
        return out

    rc_ids = encode(ref_chars)
    ac_ids = encode(asr_chars)
    rp_ids = encode(ref_py)
    ap_ids = encode(asr_py)

    mapping = _dp_impl(rc_ids, ac_ids, rp_ids, ap_ids)
    return mapping, ref_py, asr_py


def repair_monotonic(verses_out: list[dict], duration_ms: int) -> int:
    repaired = 0
    n = len(verses_out)
    # Fill missing verses by linear interpolation from neighbors
    for i, v in enumerate(verses_out):
        if v["start_ms"] is None or v["end_ms"] is None:
            repaired += 1
            prev_end = 0
            for p in range(i - 1, -1, -1):
                if verses_out[p]["end_ms"] is not None:
                    prev_end = verses_out[p]["end_ms"]
                    break
            next_start = duration_ms
            for q in range(i + 1, n):
                if verses_out[q]["start_ms"] is not None:
                    next_start = verses_out[q]["start_ms"]
                    break
            v["start_ms"] = prev_end
            v["end_ms"] = max(prev_end + 100, min(next_start, duration_ms))
            v["repaired"] = True

    # Enforce strict ordering & bounds
    prev_start = 0
    for i, v in enumerate(verses_out):
        s = max(0, min(int(v["start_ms"]), max(0, duration_ms - 50)))
        e = max(0, min(int(v["end_ms"]), duration_ms))
        if s < prev_start:
            s = prev_start
            v["repaired"] = True
            repaired += 1
        if e <= s:
            nxt = verses_out[i + 1]["start_ms"] if i + 1 < n and verses_out[i + 1]["start_ms"] > s else min(duration_ms, s + 500)
            e = max(s + 50, min(duration_ms, nxt))
            v["repaired"] = True
            repaired += 1
        v["start_ms"] = s
        v["end_ms"] = e
        prev_start = s
    return repaired


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--only", type=str, default="", help="Comma-separated book_id:chapter for smoke test, e.g. 1:1,19:23,40:5")
    parser.add_argument("--reset", action="store_true", help="Clear existing aligned_chapters.jsonl before running")
    args = parser.parse_args()

    corpus = json.loads(CORPUS_JSON.read_text(encoding="utf-8"))
    manifest = json.loads(MANIFEST_JSON.read_text(encoding="utf-8"))
    audio_map = {(c["book_id"], c["chapter"]): c for c in manifest["chapters"]}

    # Build flat task list
    tasks = []
    for book in corpus["books"]:
        bid = book["id"]
        for ch in book["chapters"]:
            cnum = ch["chapter"]
            tasks.append((bid, book["code"], cnum, ch, audio_map[(bid, cnum)]))

    is_smoke = bool(args.only.strip())
    out_jsonl = SMOKE_JSONL if is_smoke else ALIGNED_JSONL
    if is_smoke:
        wanted = set()
        for pair in args.only.split(","):
            b_s, c_s = pair.strip().split(":")
            wanted.add((int(b_s), int(c_s)))
        tasks = [t for t in tasks if (t[0], t[2]) in wanted]
        if out_jsonl.exists():
            out_jsonl.unlink()
    elif args.reset and out_jsonl.exists():
        out_jsonl.unlink()

    done_keys = set()
    if out_jsonl.exists():
        with out_jsonl.open("r", encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if not line:
                    continue
                rec = json.loads(line)
                done_keys.add((rec["book_id"], rec["chapter"]))
        print(f"Resuming: {len(done_keys)} chapters already completed in {out_jsonl.name}")

    pending = [t for t in tasks if (t[0], t[2]) not in done_keys]
    print(f"Tasks to run: {len(pending)} / {len(tasks)} | Numba JIT: {HAS_NUMBA}")
    if not pending:
        print("All requested chapters are already aligned!")
        return

    print("Loading FunASR paraformer-zh + fsmn-vad on cuda:0 ...")
    t_load0 = time.perf_counter()
    model = AutoModel(
        model="paraformer-zh",
        vad_model="fsmn-vad",
        device="cuda:0",
        disable_update=True,
        disable_pbar=True,
    )
    print(f"Model loaded in {time.perf_counter() - t_load0:.2f}s")

    t_start = time.perf_counter()
    processed_now = 0
    match_rates_sum = 0.0
    low_chapters = 0

    with out_jsonl.open("a", encoding="utf-8") as out_f:
        for bid, bcode, cnum, ch_data, aud in pending:
            mp3_to_wav16k(aud["src_path"], TMP_WAV)
            t0 = time.perf_counter()
            res = model.generate(input=str(TMP_WAV), batch_size_s=300)
            infer_s = time.perf_counter() - t0

            raw_text = res[0].get("text", "") if res else ""
            timestamps = res[0].get("timestamp", []) if res else []
            asr_pairs = parse_asr_tokens(raw_text, timestamps)
            asr_chars = [p[0] for p in asr_pairs]

            ref_chars = []
            verse_spans = []
            for v in ch_data["verses"]:
                c_start = len(ref_chars)
                v_chars = CJK_RE.findall(v["text_sc"])
                ref_chars.extend(v_chars)
                c_end = len(ref_chars)
                verse_spans.append((v["verse"], c_start, c_end))

            t_dp0 = time.perf_counter()
            ref_to_asr, ref_py, asr_py = semi_global_align(ref_chars, asr_chars)
            dp_s = time.perf_counter() - t_dp0

            first_used_asr = next((idx for idx in ref_to_asr if idx is not None), 0)
            skipped_intro = "".join(asr_chars[:first_used_asr])

            # Optional Psalm \d superscription alignment in leading skipped ASR
            sup_start_ms = None
            sup_end_ms = None
            sup_match_rate = None
            if ch_data["superscription_sc"] and first_used_asr > 0:
                sup_chars = CJK_RE.findall(ch_data["superscription_sc"])
                if sup_chars:
                    intro_pairs = asr_pairs[:first_used_asr]
                    intro_chars = [p[0] for p in intro_pairs]
                    s_map, s_rpy, s_apy = semi_global_align(sup_chars, intro_chars)
                    s_matched = [x for x in s_map if x is not None]
                    s_good = sum(
                        1 for k, ai in enumerate(s_map)
                        if ai is not None and (sup_chars[k] == intro_chars[ai] or s_rpy[k] == s_apy[ai])
                    )
                    sup_match_rate = round(s_good / len(sup_chars), 4)
                    if sup_match_rate >= 0.6 and s_matched:
                        sup_start_ms = intro_pairs[s_matched[0]][1]
                        sup_end_ms = intro_pairs[s_matched[-1]][2]

            verses_out = []
            total_good = 0
            for v_num, c_start, c_end in verse_spans:
                matched_indices = [ref_to_asr[k] for k in range(c_start, c_end) if ref_to_asr[k] is not None]
                good = 0
                for k in range(c_start, c_end):
                    ai = ref_to_asr[k]
                    if ai is not None and (ref_chars[k] == asr_chars[ai] or ref_py[k] == asr_py[ai]):
                        good += 1
                total_good += good
                v_len = max(1, c_end - c_start)
                m_rate = round(good / v_len, 4)

                if matched_indices:
                    s_ms = asr_pairs[matched_indices[0]][1]
                    e_ms = asr_pairs[matched_indices[-1]][2]
                else:
                    s_ms = None
                    e_ms = None

                verses_out.append({
                    "verse": v_num,
                    "start_ms": s_ms,
                    "end_ms": e_ms,
                    "match_rate": m_rate,
                    "repaired": False,
                })

            repaired_count = repair_monotonic(verses_out, aud["duration_ms"])
            overall_match = round(total_good / max(1, len(ref_chars)), 4)

            rec = {
                "book_id": bid,
                "book_code": bcode,
                "chapter": cnum,
                "audio_file": aud["audio_file"],
                "duration_ms": aud["duration_ms"],
                "infer_s": round(infer_s, 3),
                "dp_s": round(dp_s, 4),
                "overall_match_rate": overall_match,
                "repaired_verses": repaired_count,
                "skipped_intro": skipped_intro,
                "superscription_start_ms": sup_start_ms,
                "superscription_end_ms": sup_end_ms,
                "superscription_match_rate": sup_match_rate,
                "verses": verses_out,
            }
            out_f.write(json.dumps(rec, ensure_ascii=False) + "\n")
            out_f.flush()

            processed_now += 1
            match_rates_sum += overall_match
            if overall_match < 0.90:
                low_chapters += 1

            total_done = len(done_keys) + processed_now
            if is_smoke:
                print(
                    f"[SMOKE] {bcode} {cnum} | dur={aud['duration_ms']/1000:.1f}s | infer={infer_s:.2f}s | dp={dp_s:.4f}s | "
                    f"match={overall_match*100:.2f}% | repaired={repaired_count} | intro='{skipped_intro}'"
                )
                if ch_data["superscription_sc"]:
                    print(
                        f"        superscription='{ch_data['superscription_sc']}' -> "
                        f"{sup_start_ms}..{sup_end_ms} ms (match={sup_match_rate})"
                    )
                for v in verses_out[:3]:
                    print(f"        v{v['verse']:02d}: {v['start_ms']/1000:6.2f}s - {v['end_ms']/1000:6.2f}s ({v['match_rate']*100:.1f}%)")
            elif processed_now == 1 or processed_now % 20 == 0 or processed_now == len(pending):
                elapsed = time.perf_counter() - t_start
                rate = processed_now / max(elapsed, 1e-6)
                rem = (len(pending) - processed_now) / max(rate, 1e-6)
                avg_m = (match_rates_sum / processed_now) * 100
                print(
                    f"[{total_done:4d}/{len(tasks)}] {total_done/len(tasks)*100:5.1f}% | "
                    f"last={bcode} {cnum} ({overall_match*100:.1f}%) | "
                    f"elapsed={elapsed/60:.1f}m | ETA={rem/60:.1f}m | avg_match={avg_m:.2f}% | <90%={low_chapters}",
                    flush=True,
                )

    if TMP_WAV.exists():
        TMP_WAV.unlink()
    print(f"Finished! Total elapsed: {(time.perf_counter() - t_start)/60:.2f} min -> {out_jsonl}")


if __name__ == "__main__":
    main()

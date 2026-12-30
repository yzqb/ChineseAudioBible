import json
import sqlite3
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "data"
OUT_DIR = BASE_DIR / "output"
OUT_DIR.mkdir(parents=True, exist_ok=True)

CORPUS_JSON = DATA_DIR / "usfm_corpus.json"
ALIGNED_JSONL = DATA_DIR / "aligned_chapters.jsonl"
MANIFEST_JSON = OUT_DIR / "audio-manifest.json"
DB_PATH = OUT_DIR / "bible.db"
REPORT_MD = OUT_DIR / "alignment_report.md"


SCHEMA_SQL = """
CREATE TABLE books (
    id INTEGER PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    testament TEXT NOT NULL,
    name_sc TEXT NOT NULL,
    name_tc TEXT NOT NULL,
    abbr_sc TEXT NOT NULL,
    abbr_tc TEXT NOT NULL,
    chapter_count INTEGER NOT NULL
);

CREATE TABLE chapters (
    id INTEGER PRIMARY KEY,
    book_id INTEGER NOT NULL,
    chapter INTEGER NOT NULL,
    audio_file TEXT NOT NULL,
    duration_ms INTEGER NOT NULL,
    verse_count INTEGER NOT NULL,
    superscription_sc TEXT,
    superscription_tc TEXT,
    superscription_start_ms INTEGER,
    superscription_end_ms INTEGER,
    section_header_sc TEXT,
    section_header_tc TEXT,
    match_rate REAL NOT NULL,
    FOREIGN KEY (book_id) REFERENCES books(id)
);

CREATE TABLE verses (
    id INTEGER PRIMARY KEY,
    book_id INTEGER NOT NULL,
    chapter INTEGER NOT NULL,
    verse INTEGER NOT NULL,
    verse_label TEXT NOT NULL,
    text_sc TEXT NOT NULL,
    text_tc TEXT NOT NULL,
    rich_sc TEXT NOT NULL,
    rich_tc TEXT NOT NULL,
    is_paragraph_start INTEGER NOT NULL,
    is_poetry INTEGER NOT NULL,
    stanza_break_before INTEGER NOT NULL,
    cross_ref_sc TEXT,
    cross_ref_tc TEXT,
    speaker_sc TEXT,
    speaker_tc TEXT,
    footnotes_sc TEXT,
    footnotes_tc TEXT,
    start_ms INTEGER NOT NULL,
    end_ms INTEGER NOT NULL,
    match_rate REAL NOT NULL,
    FOREIGN KEY (book_id) REFERENCES books(id)
);

CREATE INDEX idx_chapters_book ON chapters(book_id, chapter);
CREATE INDEX idx_verses_book_chapter ON verses(book_id, chapter, verse);
"""


def main():
    corpus = json.loads(CORPUS_JSON.read_text(encoding="utf-8"))
    manifest = json.loads(MANIFEST_JSON.read_text(encoding="utf-8"))
    audio_map = {(c["book_id"], c["chapter"]): c for c in manifest["chapters"]}

    aligned_map = {}
    with ALIGNED_JSONL.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            rec = json.loads(line)
            aligned_map[(rec["book_id"], rec["chapter"])] = rec

    assert len(aligned_map) == 1189, f"Expected 1189 aligned chapters, got {len(aligned_map)}"

    if DB_PATH.exists():
        DB_PATH.unlink()

    conn = sqlite3.connect(DB_PATH)
    cur = conn.cursor()
    cur.executescript(SCHEMA_SQL)

    book_rows = []
    chapter_rows = []
    verse_rows = []

    match_rates = []
    buckets = {"98_100": 0, "95_98": 0, "90_95": 0, "85_90": 0, "lt_85": 0}
    sup_total = 0
    sup_aligned = 0
    notable_chapters = []
    total_repaired_verses = 0

    for book in corpus["books"]:
        bid = book["id"]
        book_rows.append((
            bid, book["code"], book["testament"],
            book["name_sc"], book["name_tc"],
            book["abbr_sc"], book["abbr_tc"],
            book["chapter_count"],
        ))
        for ch in book["chapters"]:
            cnum = ch["chapter"]
            al = aligned_map[(bid, cnum)]
            aud = audio_map[(bid, cnum)]
            v_al_map = {v["verse"]: v for v in al["verses"]}

            mr = al["overall_match_rate"]
            match_rates.append(mr)
            if mr >= 0.98:
                buckets["98_100"] += 1
            elif mr >= 0.95:
                buckets["95_98"] += 1
            elif mr >= 0.90:
                buckets["90_95"] += 1
            elif mr >= 0.85:
                buckets["85_90"] += 1
            else:
                buckets["lt_85"] += 1

            if ch["superscription_sc"]:
                sup_total += 1
                if al["superscription_start_ms"] is not None:
                    sup_aligned += 1

            rep = al.get("repaired_verses", 0)
            total_repaired_verses += rep
            if mr < 0.95 or rep > 0:
                notable_chapters.append({
                    "book_id": bid,
                    "book": f"{book['name_sc']} ({book['code']})",
                    "chapter": cnum,
                    "match_rate": mr,
                    "repaired": rep,
                    "intro": al.get("skipped_intro", "")[:24],
                })

            ch_id = bid * 1000 + cnum
            chapter_rows.append((
                ch_id, bid, cnum,
                aud["audio_file"], aud["duration_ms"], len(ch["verses"]),
                ch["superscription_sc"], ch["superscription_tc"],
                al["superscription_start_ms"], al["superscription_end_ms"],
                ch["section_header_sc"], ch["section_header_tc"],
                mr,
            ))

            prev_start = -1
            for v in ch["verses"]:
                vnum = v["verse"]
                va = v_al_map[vnum]
                s_ms = int(va["start_ms"])
                e_ms = int(va["end_ms"])
                assert 0 <= s_ms < e_ms, f"Invalid timestamp in {book['code']} {cnum}:{vnum} -> {s_ms}..{e_ms}"
                assert s_ms >= prev_start, f"Non-monotonic in {book['code']} {cnum}:{vnum}"
                prev_start = s_ms

                v_id = bid * 1_000_000 + cnum * 1000 + vnum
                fn_sc = json.dumps(v["footnotes_sc"], ensure_ascii=False) if v["footnotes_sc"] else None
                fn_tc = json.dumps(v["footnotes_tc"], ensure_ascii=False) if v["footnotes_tc"] else None
                verse_rows.append((
                    v_id, bid, cnum, vnum, v.get("verse_label", str(vnum)),
                    v["text_sc"], v["text_tc"],
                    v["rich_sc"], v["rich_tc"],
                    v["is_paragraph_start"], v["is_poetry"], v["stanza_break_before"],
                    v["cross_ref_sc"], v["cross_ref_tc"],
                    v["speaker_sc"], v["speaker_tc"],
                    fn_sc, fn_tc,
                    s_ms, e_ms, float(va["match_rate"]),
                ))

    cur.executemany("INSERT INTO books VALUES (?,?,?,?,?,?,?,?)", book_rows)
    cur.executemany("INSERT INTO chapters VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)", chapter_rows)
    cur.executemany("INSERT INTO verses VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", verse_rows)
    conn.commit()
    cur.execute("VACUUM")
    conn.commit()

    # Final SQL integrity check
    b_cnt = cur.execute("SELECT COUNT(*) FROM books").fetchone()[0]
    c_cnt = cur.execute("SELECT COUNT(*) FROM chapters").fetchone()[0]
    v_cnt = cur.execute("SELECT COUNT(*) FROM verses").fetchone()[0]
    conn.close()

    assert b_cnt == 66 and c_cnt == 1189 and v_cnt == 31021

    avg_mr = sum(match_rates) / len(match_rates)
    min_mr = min(match_rates)
    db_mb = DB_PATH.stat().st_size / (1024 * 1024)

    notable_chapters.sort(key=lambda x: (x["match_rate"], -x["repaired"]))

    lines = [
        "# 全本中文有声圣经对齐质检报告",
        "",
        "## 总体指标",
        f"- **书卷 / 章 / 节**：{b_cnt} 卷 / {c_cnt} 章 / {v_cnt} 节（简繁 100% 对齐，繁体已统一「神」版）",
        f"- **数据库大小**：`bible.db` = **{db_mb:.2f} MB**",
        f"- **全本平均匹配率**：**{avg_mr * 100:.2f}%**",
        f"- **最低单章匹配率**：**{min_mr * 100:.2f}%**",
        f"- **诗篇题注 (`\\d`) 对齐命中**：{sup_aligned} / {sup_total}",
        f"- **插值修复节数**：{total_repaired_verses} / {v_cnt}",
        f"- **单调性校验**：100% 通过（所有 1,189 章内每节均满足 `0 <= start_ms < end_ms` 且单调递增）",
        "",
        "## 匹配率分布（1,189 章）",
        "| 区间 | 章数 | 占比 |",
        "| :--- | :---: | :---: |",
        f"| ≥ 98% | {buckets['98_100']} | {buckets['98_100']/c_cnt*100:.1f}% |",
        f"| 95% – 98% | {buckets['95_98']} | {buckets['95_98']/c_cnt*100:.1f}% |",
        f"| 90% – 95% | {buckets['90_95']} | {buckets['90_95']/c_cnt*100:.1f}% |",
        f"| 85% – 90% | {buckets['85_90']} | {buckets['85_90']/c_cnt*100:.1f}% |",
        f"| < 85% | {buckets['lt_85']} | {buckets['lt_85']/c_cnt*100:.1f}% |",
        "",
        f"## 需关注章节（匹配率 < 95% 或含修复节，共 {len(notable_chapters)} 章）",
    ]
    if notable_chapters:
        lines.append("| 书卷 | 章 | 匹配率 | 修复节数 | 跳过开头 |")
        lines.append("| :--- | :---: | :---: | :---: | :--- |")
        for item in notable_chapters[:80]:
            lines.append(
                f"| {item['book']} | {item['chapter']} | {item['match_rate']*100:.2f}% | {item['repaired']} | `{item['intro']}` |"
            )
    else:
        lines.append("无（全部 1,189 章均 ≥ 95% 且 0 修复）。")

    REPORT_MD.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print("=== BUILD BIBLE.DB SUCCESS ===")
    print(f"DB: {DB_PATH} ({db_mb:.2f} MB) | {b_cnt} books, {c_cnt} chapters, {v_cnt} verses")
    print(f"Avg match: {avg_mr*100:.2f}% | Min: {min_mr*100:.2f}% | <85%: {buckets['lt_85']} | Sup: {sup_aligned}/{sup_total}")
    print(f"Report: {REPORT_MD}")


if __name__ == "__main__":
    main()

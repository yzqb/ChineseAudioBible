import difflib
import json
import re
import urllib.request
import zipfile
from pathlib import Path

from pypinyin import Style, lazy_pinyin

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "data"
DATA_DIR.mkdir(parents=True, exist_ok=True)

USFM_SC_URL = "https://ebible.org/Scriptures/cmn-cu89s_usfm.zip"
USFM_TC_URL = "https://ebible.org/Scriptures/cmn-cu89t_usfm.zip"
USFM_SC_ZIP = DATA_DIR / "cmn-cu89s_usfm.zip"
USFM_TC_ZIP = DATA_DIR / "cmn-cu89t_usfm.zip"
OUT_JSON = DATA_DIR / "usfm_corpus.json"

# Standard 66-book canon: (book_id, usfm_code, testament, abbr_sc, abbr_tc)
BOOKS_META = [
    (1, "GEN", "OT", "创", "創"), (2, "EXO", "OT", "出", "出"), (3, "LEV", "OT", "利", "利"),
    (4, "NUM", "OT", "民", "民"), (5, "DEU", "OT", "申", "申"), (6, "JOS", "OT", "书", "書"),
    (7, "JDG", "OT", "士", "士"), (8, "RUT", "OT", "得", "得"), (9, "1SA", "OT", "撒上", "撒上"),
    (10, "2SA", "OT", "撒下", "撒下"), (11, "1KI", "OT", "王上", "王上"), (12, "2KI", "OT", "王下", "王下"),
    (13, "1CH", "OT", "代上", "代上"), (14, "2CH", "OT", "代下", "代下"), (15, "EZR", "OT", "拉", "拉"),
    (16, "NEH", "OT", "尼", "尼"), (17, "EST", "OT", "斯", "斯"), (18, "JOB", "OT", "伯", "伯"),
    (19, "PSA", "OT", "诗", "詩"), (20, "PRO", "OT", "箴", "箴"), (21, "ECC", "OT", "传", "傳"),
    (22, "SNG", "OT", "歌", "歌"), (23, "ISA", "OT", "赛", "賽"), (24, "JER", "OT", "耶", "耶"),
    (25, "LAM", "OT", "哀", "哀"), (26, "EZK", "OT", "结", "結"), (27, "DAN", "OT", "但", "但"),
    (28, "HOS", "OT", "何", "何"), (29, "JOL", "OT", "珥", "珥"), (30, "AMO", "OT", "摩", "摩"),
    (31, "OBA", "OT", "俄", "俄"), (32, "JON", "OT", "拿", "拿"), (33, "MIC", "OT", "弥", "彌"),
    (34, "NAM", "OT", "鸿", "鴻"), (35, "HAB", "OT", "哈", "哈"), (36, "ZEP", "OT", "番", "番"),
    (37, "HAG", "OT", "该", "該"), (38, "ZEC", "OT", "亚", "亞"), (39, "MAL", "OT", "玛", "瑪"),
    (40, "MAT", "NT", "太", "太"), (41, "MRK", "NT", "可", "可"), (42, "LUK", "NT", "路", "路"),
    (43, "JHN", "NT", "约", "約"), (44, "ACT", "NT", "徒", "徒"), (45, "ROM", "NT", "罗", "羅"),
    (46, "1CO", "NT", "林前", "林前"), (47, "2CO", "NT", "林後", "林後"), (48, "GAL", "NT", "加", "加"),
    (49, "EPH", "NT", "弗", "弗"), (50, "PHP", "NT", "腓", "腓"), (51, "COL", "NT", "西", "西"),
    (52, "1TH", "NT", "帖前", "帖前"), (53, "2TH", "NT", "帖后", "帖後"), (54, "1TI", "NT", "提前", "提前"),
    (55, "2TI", "NT", "提后", "提後"), (56, "TIT", "NT", "多", "多"), (57, "PHM", "NT", "门", "門"),
    (58, "HEB", "NT", "来", "來"), (59, "JAS", "NT", "雅", "雅"), (60, "1PE", "NT", "彼前", "彼前"),
    (61, "2PE", "NT", "彼后", "彼後"), (62, "1JN", "NT", "约一", "約一"), (63, "2JN", "NT", "约二", "約二"),
    (64, "3JN", "NT", "约三", "約三"), (65, "JUD", "NT", "犹", "猶"), (66, "REV", "NT", "启", "啟"),
]
# Fix 2CO abbr_sc to simplified 干脆统一简体: 林后
BOOKS_META = [
    (bid, code, test, ("林后" if code == "2CO" else asc), atc)
    for (bid, code, test, asc, atc) in BOOKS_META
]

FOOTNOTE_RE = re.compile(r"\\f\s+\S+\s*(.*?)\\f\*")
INLINE_PN_RE = re.compile(r"\\\+?pn\s+(.*?)\\\+?pn\*")
INLINE_ADD_RE = re.compile(r"\\\+?add\s+(.*?)\\\+?add\*")
INLINE_QS_RE = re.compile(r"\\\+?qs\s+(.*?)\\\+?qs\*")
INLINE_FV_RE = re.compile(r"\\\+?fv\s+(.*?)\\\+?fv\*")
RESIDUAL_TAG_RE = re.compile(r"\\[^\s\u4e00-\u9fff]+")
FT_EXTRACT_RE = re.compile(r"\\ft\s+(.*)")

# Characters silently dropped by eBible.org's historical GB2312 conversion of cmn-cu89s
DROPPED_TC_TO_SC = {
    "崙": "仑",
    "蔯": "陈",
    "繸": "繸",
    "讟": "渎",
    "鵀": "鵀",
    "鐏": "鐏",
}


def _char_key(ch: str) -> str:
    if "\u4e00" <= ch <= "\u9fff":
        py = lazy_pinyin(ch, style=Style.NORMAL)
        return py[0] if py else ch
    if ch in ("‧", "·"):
        return "·"
    return ch


def repair_dropped_sc_from_tc(sc_str: str, tc_str: str) -> tuple[str, int]:
    """Restore GB2312-dropped characters in sc_str using intact tc_str via pinyin-aligned diff."""
    if not any(c in tc_str for c in DROPPED_TC_TO_SC):
        return sc_str, 0

    sc_keys = [_char_key(c) for c in sc_str]
    tc_keys = [_char_key(c) for c in tc_str]
    sm = difflib.SequenceMatcher(None, sc_keys, tc_keys, autojunk=False)
    out = []
    fixed = 0

    for tag, i1, i2, j1, j2 in sm.get_opcodes():
        if tag == "equal":
            out.append(sc_str[i1:i2])
        elif tag == "replace":
            sc_seg = sc_str[i1:i2]
            tc_seg = tc_str[j1:j2]
            if sc_seg.strip() == "" and all(c in DROPPED_TC_TO_SC for c in tc_seg):
                for c in tc_seg:
                    out.append(DROPPED_TC_TO_SC[c])
                    fixed += 1
            elif len(sc_seg) == len(tc_seg):
                for a, b in zip(sc_seg, tc_seg):
                    if a == " " and b in DROPPED_TC_TO_SC:
                        out.append(DROPPED_TC_TO_SC[b])
                        fixed += 1
                    else:
                        out.append(a)
            else:
                # Handle mixed replace where a dropped char is adjacent to punctuation/space
                rebuilt = []
                # Replace spaces corresponding to dropped chars if any
                dropped_in_seg = [DROPPED_TC_TO_SC[c] for c in tc_seg if c in DROPPED_TC_TO_SC]
                if dropped_in_seg and " " in sc_seg:
                    d_idx = 0
                    for ch in sc_seg:
                        if ch == " " and d_idx < len(dropped_in_seg):
                            rebuilt.append(dropped_in_seg[d_idx])
                            d_idx += 1
                            fixed += 1
                        else:
                            rebuilt.append(ch)
                    out.append("".join(rebuilt))
                else:
                    out.append(sc_seg)
        elif tag == "insert":
            tc_seg = tc_str[j1:j2]
            for c in tc_seg:
                if c in DROPPED_TC_TO_SC:
                    out.append(DROPPED_TC_TO_SC[c])
                    fixed += 1
        elif tag == "delete":
            out.append(sc_str[i1:i2])

    return "".join(out), fixed


def rich_to_plain(rich: str) -> str:
    plain = re.sub(r"\[f:\d+\]", "", rich)
    plain = plain.replace("{{", "").replace("}}", "")
    plain = plain.replace("[[", "").replace("]]", "")
    plain = plain.replace("<<", "").replace(">>", "")
    plain = plain.replace("\n", " ")
    plain = re.sub(r"\s+", " ", plain).strip()
    plain = re.sub(r"(?<=[\u4e00-\u9fff\u3000-\u303f\uff00-\uffef「」『』—－·‧]) +", "", plain)
    plain = re.sub(r" +(?=[\u4e00-\u9fff\u3000-\u303f\uff00-\uffef「」『』—－·‧])", "", plain)
    return plain


def normalize_rich_lines(rich: str) -> str:
    """Clean stray spaces inside CJK text, proper names, and around footnotes while preserving newlines."""
    lines = []
    for raw_ln in rich.split("\n"):
        ln = raw_ln.strip()
        if not ln:
            continue
        # Strip spaces inside {{...}} and [[...]]
        ln = re.sub(r"\{\{\s*(.*?)\s*\}\}", r"{{\1}}", ln)
        ln = re.sub(r"\[\[\s*(.*?)\s*\]\]", r"[[\1]]", ln)
        # Strip spaces around footnote tokens [f:N]
        ln = re.sub(r"\s*(\[f:\d+\])\s*", r"\1", ln)
        # Strip spaces before <<Selah>> (client parser prepends its own visual space)
        ln = re.sub(r"\s*(<<.*?>>)", r"\1", ln)
        # Strip stray ASCII spaces adjacent to CJK chars / CJK punctuation / inline markers
        ln = re.sub(r"(?<=[\u4e00-\u9fff\u3000-\u303f\uff00-\uffef「」『』—－·‧\}\]]) +", "", ln)
        ln = re.sub(r" +(?=[\u4e00-\u9fff\u3000-\u303f\uff00-\uffef「」『』—－·‧\{\[])", "", ln)
        ln = re.sub(r" +", " ", ln).strip()
        lines.append(ln)
    return "\n".join(lines)


def download_if_missing(url: str, dest: Path):
    if dest.exists() and dest.stat().st_size > 100_000:
        print(f"Using cached {dest.name} ({dest.stat().st_size:,} bytes)")
        return
    print(f"Downloading {url} -> {dest} ...")
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"})
    with urllib.request.urlopen(req, timeout=60) as resp, dest.open("wb") as out:
        out.write(resp.read())
    print(f"Downloaded {dest.name} ({dest.stat().st_size:,} bytes)")


def read_usfm_zip(zip_path: Path) -> dict[str, str]:
    result = {}
    with zipfile.ZipFile(zip_path, "r") as zf:
        for name in zf.namelist():
            m = re.match(r"^\d+-([1-3A-Z]{3}).*\.usfm$", Path(name).name)
            if m:
                code = m.group(1)
                result[code] = zf.read(name).decode("utf-8")
    return result


def clean_inline(raw: str, is_tc: bool, footnotes_out: list[str] | None = None) -> tuple[str, str]:
    r"""
    Returns (plain_text, rich_text).
    rich_text markers:
      {{...}} = \pn (proper name)
      [[...]] = \add (translator added word)
      <<...>> = \qs (Selah)
      [f:N]   = footnote N index
    """
    s = raw.replace("\u3000", "").replace("......", "……")
    if is_tc:
        s = s.replace("上帝", "神")

    # Extract footnotes
    def repl_fn(m: re.Match) -> str:
        body = m.group(1).strip()
        # Strip \fr ... before \ft
        ft_m = FT_EXTRACT_RE.search(body)
        fn_text = ft_m.group(1).strip() if ft_m else body
        # Clean any inline tags inside footnote
        fn_text = INLINE_PN_RE.sub(r"\1", fn_text)
        fn_text = INLINE_ADD_RE.sub(r"\1", fn_text)
        fn_text = INLINE_QS_RE.sub(r"\1", fn_text)
        fn_text = INLINE_FV_RE.sub(r"\1", fn_text)
        fn_text = re.sub(r"\\\+?f[rtqv]\*?\s*", "", fn_text).strip()
        fn_text = fn_text.replace("*", "").replace("......", "……")
        if footnotes_out is not None:
            idx = len(footnotes_out)
            footnotes_out.append(fn_text)
            return f"[f:{idx}]"
        return ""

    s_with_fn_tokens = FOOTNOTE_RE.sub(repl_fn, s)

    # Rich text conversion (handle nested \+pn / \+qs / \+fv first, then outer \add)
    rich = INLINE_PN_RE.sub(r"{{\1}}", s_with_fn_tokens)
    rich = INLINE_QS_RE.sub(r"<<\1>>", rich)
    rich = INLINE_FV_RE.sub(r"\1", rich)
    rich = INLINE_ADD_RE.sub(r"[[\1]]", rich)
    # Remove any stray upstream asterisks left over from broken USFM tags (e.g. EST 2:20, 7:2 TC)
    rich = rich.replace("*", "")
    rich = normalize_rich_lines(rich)

    plain = rich_to_plain(rich)
    return plain, rich


def parse_book_usfm(usfm_text: str, is_tc: bool) -> dict:
    book_name = ""
    chapters = {}  # chapter_num -> dict
    cur_ch_num = None
    cur_ch = None
    cur_verse = None

    pending_section_header = None
    pending_para = False
    pending_stanza = False
    in_poetry = False
    pending_cross_ref = None
    pending_speaker = None
    pending_prefix = ""
    OPEN_ONLY_PUNCT = set("（(「『“‘《〈【")

    for raw_line in usfm_text.splitlines():
        line = raw_line.strip()
        if not line:
            continue

        m_tag = re.match(r"^\\([a-z0-9]+)(?:\s+(.*))?$", line)
        if not m_tag:
            # Continuation text without tag (rare)
            if cur_verse is not None:
                p_txt, r_txt = clean_inline(line, is_tc, cur_verse["footnotes"])
                if p_txt:
                    cur_verse["text"] += p_txt
                    cur_verse["rich"] += r_txt
            continue

        tag = m_tag.group(1)
        arg = (m_tag.group(2) or "").strip()

        if tag in ("id", "toc1", "toc3"):
            continue
        elif tag in ("h", "toc2", "mt1"):
            if not book_name and arg:
                cleaned = arg.replace("\u3000", "").strip()
                if is_tc:
                    cleaned = cleaned.replace("上帝", "神")
                book_name = cleaned
        elif tag in ("ms1", "s2"):
            p_hdr, _ = clean_inline(arg, is_tc, None)
            if p_hdr:
                if cur_ch is not None and not cur_ch["verses"]:
                    cur_ch["section_header"] = (
                        f"{cur_ch['section_header']} / {p_hdr}" if cur_ch["section_header"] else p_hdr
                    )
                else:
                    pending_section_header = (
                        f"{pending_section_header} / {p_hdr}" if pending_section_header else p_hdr
                    )
        elif tag == "c":
            cur_ch_num = int(arg)
            cur_ch = {
                "chapter": cur_ch_num,
                "superscription": None,
                "section_header": pending_section_header,
                "verses": [],
            }
            chapters[cur_ch_num] = cur_ch
            pending_section_header = None
            cur_verse = None
            pending_para = False
            pending_stanza = False
            in_poetry = False
            pending_cross_ref = None
            pending_speaker = None
            pending_prefix = ""
        elif tag == "d":
            p_sup, _ = clean_inline(arg, is_tc, None)
            if cur_ch is not None and p_sup:
                cur_ch["superscription"] = p_sup
        elif tag in ("p", "m"):
            pending_para = True
            in_poetry = False
            if arg:
                stripped_arg = arg.replace("\u3000", "").strip()
                if stripped_arg and all(c in OPEN_ONLY_PUNCT for c in stripped_arg):
                    pending_prefix += stripped_arg
                elif cur_verse is not None:
                    p_txt, r_txt = clean_inline(arg, is_tc, cur_verse["footnotes"])
                    if p_txt:
                        cur_verse["rich"] = normalize_rich_lines(cur_verse["rich"] + "\n" + r_txt)
                        cur_verse["text"] = rich_to_plain(cur_verse["rich"])
        elif tag == "b":
            pending_stanza = True
        elif tag == "r":
            p_ref, _ = clean_inline(arg, is_tc, None)
            if p_ref:
                pending_cross_ref = p_ref
        elif tag == "sp":
            p_sp, _ = clean_inline(arg, is_tc, None)
            if p_sp:
                pending_speaker = p_sp
        elif tag == "q1":
            in_poetry = True
            if arg:
                stripped_arg = arg.replace("\u3000", "").strip()
                if stripped_arg and all(c in OPEN_ONLY_PUNCT for c in stripped_arg):
                    pending_prefix += stripped_arg
                elif cur_verse is not None:
                    p_txt, r_txt = clean_inline(arg, is_tc, cur_verse["footnotes"])
                    if p_txt:
                        cur_verse["rich"] = normalize_rich_lines(cur_verse["rich"] + "\n" + r_txt)
                        cur_verse["text"] = rich_to_plain(cur_verse["rich"])
        elif tag == "v":
            mv = re.match(r"^(\d+)(?:-(\d+))?\s*(.*)$", arg)
            if not mv:
                raise ValueError(f"Unexpected \\v format: {line}")
            v_num = int(mv.group(1))
            v_end = mv.group(2)
            v_label = f"{v_num}-{v_end}" if v_end else str(v_num)
            v_body = (pending_prefix + mv.group(3).strip()) if pending_prefix else mv.group(3).strip()
            pending_prefix = ""
            fns = []
            p_txt, r_txt = clean_inline(v_body, is_tc, fns)
            cur_verse = {
                "verse": v_num,
                "verse_label": v_label,
                "text": p_txt,
                "rich": r_txt,
                "is_paragraph_start": 1 if pending_para else 0,
                "is_poetry": 1 if in_poetry else 0,
                "stanza_break_before": 1 if pending_stanza else 0,
                "cross_ref": pending_cross_ref,
                "speaker": pending_speaker,
                "footnotes": fns,
            }
            cur_ch["verses"].append(cur_verse)
            pending_para = False
            pending_stanza = False
            pending_cross_ref = None
            pending_speaker = None
        else:
            raise ValueError(f"Unhandled USFM tag '\\{tag}' in line: {line}")

    # Post-pass: move any dangling trailing opening bracket/quote (e.g. （ 「 『) from verse N-1 to start of verse N
    MOVE_OPEN_PUNCT = ("（", "「", "『")
    for ch in chapters.values():
        vs_list = ch["verses"]
        for i in range(len(vs_list) - 1):
            moved = ""
            r_prev = vs_list[i]["rich"].rstrip()
            while r_prev and r_prev[-1] in MOVE_OPEN_PUNCT:
                moved = r_prev[-1] + moved
                r_prev = r_prev[:-1].rstrip()
            if moved:
                vs_list[i]["rich"] = normalize_rich_lines(r_prev)
                vs_list[i]["text"] = rich_to_plain(vs_list[i]["rich"])
                vs_list[i + 1]["rich"] = normalize_rich_lines(moved + vs_list[i + 1]["rich"])
                vs_list[i + 1]["text"] = rich_to_plain(vs_list[i + 1]["rich"])

    return {"name": book_name, "chapters": chapters}


def main():
    download_if_missing(USFM_SC_URL, USFM_SC_ZIP)
    download_if_missing(USFM_TC_URL, USFM_TC_ZIP)

    sc_files = read_usfm_zip(USFM_SC_ZIP)
    tc_files = read_usfm_zip(USFM_TC_ZIP)
    assert len(sc_files) == 66 and len(tc_files) == 66, f"Expected 66 books, got S={len(sc_files)} T={len(tc_files)}"

    corpus_books = []
    total_chapters = 0
    total_verses = 0
    total_superscriptions = 0
    total_footnotes = 0
    total_repaired_chars = 0
    residual_tags = []
    shangdi_tc_left = 0
    u3000_left = 0

    for book_id, code, testament, abbr_sc, abbr_tc in BOOKS_META:
        b_sc = parse_book_usfm(sc_files[code], is_tc=False)
        b_tc = parse_book_usfm(tc_files[code], is_tc=True)

        assert set(b_sc["chapters"].keys()) == set(b_tc["chapters"].keys()), f"Chapter mismatch in {code}"
        ch_nums = sorted(b_sc["chapters"].keys())
        merged_chapters = []

        for ch_num in ch_nums:
            ch_sc = b_sc["chapters"][ch_num]
            ch_tc = b_tc["chapters"][ch_num]
            assert len(ch_sc["verses"]) == len(ch_tc["verses"]), (
                f"Verse count mismatch in {code} {ch_num}: S={len(ch_sc['verses'])} T={len(ch_tc['verses'])}"
            )
            if ch_sc["superscription"]:
                total_superscriptions += 1

            merged_verses = []
            for vs, vt in zip(ch_sc["verses"], ch_tc["verses"]):
                assert vs["verse"] == vt["verse"], f"Verse num mismatch in {code} {ch_num}: {vs['verse']} vs {vt['verse']}"

                # Restore any GB2312-dropped characters in SC from intact TC
                fixed_rich_sc, n_fix = repair_dropped_sc_from_tc(vs["rich"], vt["rich"])
                if n_fix > 0:
                    total_repaired_chars += n_fix
                    vs["rich"] = normalize_rich_lines(fixed_rich_sc)
                    vs["text"] = rich_to_plain(vs["rich"])
                if vs["footnotes"] and vt["footnotes"] and len(vs["footnotes"]) == len(vt["footnotes"]):
                    new_fns = []
                    for f_s, f_t in zip(vs["footnotes"], vt["footnotes"]):
                        f_fixed, fn_fix = repair_dropped_sc_from_tc(f_s, f_t)
                        total_repaired_chars += fn_fix
                        new_fns.append(f_fixed)
                    vs["footnotes"] = new_fns

                # Surgical fixes for 4 upstream eBible.org missing paired brackets/quotes
                vnum = vs["verse"]
                if code == "DEU" and ch_num == 10 and vnum == 9:
                    if vs["rich"].endswith("应许他的。") and not vs["rich"].endswith("。）"):
                        vs["rich"] = vs["rich"] + "）"
                        vs["text"] = rich_to_plain(vs["rich"])
                elif code == "NUM" and ch_num == 11 and vnum == 7:
                    if not vs["rich"].startswith("（"):
                        vs["rich"] = "（" + vs["rich"]
                        vs["text"] = rich_to_plain(vs["rich"])
                    if not vt["rich"].startswith("（"):
                        vt["rich"] = "（" + vt["rich"]
                        vt["text"] = rich_to_plain(vt["rich"])
                elif code == "MAT" and ch_num == 20 and vnum == 8:
                    if vs["rich"].endswith("为止。") and not vs["rich"].endswith("。』"):
                        vs["rich"] = vs["rich"] + "』"
                        vs["text"] = rich_to_plain(vs["rich"])
                elif code == "JHN" and ch_num == 4 and vnum == 24:
                    if vs["rich"].endswith("拜他。") and not vs["rich"].endswith("。」"):
                        vs["rich"] = vs["rich"] + "」"
                        vs["text"] = rich_to_plain(vs["rich"])

                # Strict per-verse quality assertions
                all_fields = [vs["text"], vs["rich"], vt["text"], vt["rich"]] + vs["footnotes"] + vt["footnotes"]
                for field in all_fields:
                    if "\u3000" in field:
                        u3000_left += 1
                    m_res = RESIDUAL_TAG_RE.search(field)
                    if m_res:
                        residual_tags.append(f"{code} {ch_num}:{vnum} -> {m_res.group(0)}")
                    assert "*" not in field, f"Residual '*' in {code} {ch_num}:{vnum}: {field}"
                    assert "......" not in field, f"ASCII ellipsis in {code} {ch_num}:{vnum}: {field}"
                    assert "\ufffd" not in field, f"Replacement char in {code} {ch_num}:{vnum}: {field}"
                for lang_tag, rich_val, fns_val in [("SC", vs["rich"], vs["footnotes"]), ("TC", vt["rich"], vt["footnotes"])]:
                    assert not re.match(r"^-\d+", rich_val), f"Leaked merged prefix in {code} {ch_num}:{vnum} ({lang_tag}): {rich_val}"
                    assert rich_val[-1] not in "（(「『“‘《〈【", f"Trailing open punct in {code} {ch_num}:{vnum} ({lang_tag}): {rich_val}"
                    assert rich_val[0] not in "）)」』”’》〉】", f"Leading close punct in {code} {ch_num}:{vnum} ({lang_tag}): {rich_val}"
                    assert " " not in rich_val, f"Stray space in {code} {ch_num}:{vnum} ({lang_tag}): {rich_val!r}"
                    refs_in_rich = re.findall(r"\[f:(\d+)\]", rich_val)
                    assert len(refs_in_rich) == len(fns_val), f"Footnote count mismatch in {code} {ch_num}:{vnum} ({lang_tag})"
                if "上帝" in vt["text"] or "上帝" in vt["rich"]:
                    shangdi_tc_left += 1

                total_footnotes += len(vs["footnotes"])
                merged_verses.append({
                    "verse": vs["verse"],
                    "verse_label": vs["verse_label"],
                    "text_sc": vs["text"],
                    "text_tc": vt["text"],
                    "rich_sc": vs["rich"],
                    "rich_tc": vt["rich"],
                    "is_paragraph_start": vs["is_paragraph_start"],
                    "is_poetry": vs["is_poetry"],
                    "stanza_break_before": vs["stanza_break_before"],
                    "cross_ref_sc": vs["cross_ref"],
                    "cross_ref_tc": vt["cross_ref"],
                    "speaker_sc": vs["speaker"],
                    "speaker_tc": vt["speaker"],
                    "footnotes_sc": vs["footnotes"] if vs["footnotes"] else None,
                    "footnotes_tc": vt["footnotes"] if vt["footnotes"] else None,
                })
                total_verses += 1

            # Strict chapter-level parenthesis balance assertion (SC & TC)
            ch_sc_all = "".join(v["rich_sc"] for v in merged_verses)
            ch_tc_all = "".join(v["rich_tc"] for v in merged_verses)
            assert ch_sc_all.count("（") == ch_sc_all.count("）"), (
                f"Unbalanced SC parens in {code} {ch_num}: ({ch_sc_all.count('（')} vs {ch_sc_all.count('）')})"
            )
            assert ch_tc_all.count("（") == ch_tc_all.count("）"), (
                f"Unbalanced TC parens in {code} {ch_num}: ({ch_tc_all.count('（')} vs {ch_tc_all.count('）')})"
            )

            merged_chapters.append({
                "chapter": ch_num,
                "superscription_sc": ch_sc["superscription"],
                "superscription_tc": ch_tc["superscription"],
                "section_header_sc": ch_sc["section_header"],
                "section_header_tc": ch_tc["section_header"],
                "verses": merged_verses,
            })
            total_chapters += 1

        corpus_books.append({
            "id": book_id,
            "code": code,
            "testament": testament,
            "name_sc": b_sc["name"],
            "name_tc": b_tc["name"],
            "abbr_sc": abbr_sc,
            "abbr_tc": abbr_tc,
            "chapter_count": len(merged_chapters),
            "chapters": merged_chapters,
        })

    assert len(corpus_books) == 66
    assert total_chapters == 1189, f"Expected 1189 chapters, got {total_chapters}"
    assert total_verses == 31021, f"Expected 31021 verses, got {total_verses}"
    assert shangdi_tc_left == 0, f"Found {shangdi_tc_left} remaining '上帝' in TC!"
    assert u3000_left == 0, f"Found {u3000_left} remaining U+3000!"
    assert len(residual_tags) == 0, f"Found {len(residual_tags)} residual USFM tags: {residual_tags[:10]}"

    OUT_JSON.write_text(json.dumps({"books": corpus_books}, ensure_ascii=False), encoding="utf-8")
    print("=== USFM CORPUS BUILD SUCCESS ===")
    print(f"Books: {len(corpus_books)} | Chapters: {total_chapters} | Verses: {total_verses}")
    print(f"Superscriptions (\\d): {total_superscriptions} | Footnotes: {total_footnotes} | Repaired SC dropped chars: {total_repaired_chars}")
    print(f"Residual USFM tags: 0 | Residual U+3000: 0 | Residual '上帝' in TC: 0")
    print(f"Saved: {OUT_JSON} ({OUT_JSON.stat().st_size / 1024 / 1024:.2f} MB)")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Compliance copy linter for Ace Kicker repositories (Python 3 stdlib only).

Checks user-visible strings for blocked real-money, credit/debt, rake, agency,
and currency-symbol terminology. Supports android, backend, and ios repos.

Suppress genuine non-compliance exceptions (such as Play Billing / StoreKit
fallback IAP pricing or standard poker stat acronyms) by adding
`compliance-allow: <reason>` on the same line.
"""

from __future__ import annotations

import argparse
import html
import json
import os
import re
import sys
import tempfile
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable, Iterator, List, Sequence, Tuple

WORD_TERMS: Tuple[str, ...] = (
    "real money",
    "real-money",
    "cash out",
    "cash-out",
    "cashouts?",
    "withdrawals?",
    "withdraws?",
    "settlements?",
    "payouts?",
    "deposits?",
    "rakes?",
    "agents?",
    "unions?",
    "debts?",
    "owes",
    "owed",
    "owe",
    "upi",
    "inr",
    "usd",
)

CURRENCY_SYMBOLS: Tuple[str, ...] = ("₹", "$", "€", "£")

WORD_TERM_RE = re.compile(
    r"\b(?:" + "|".join(WORD_TERMS) + r")\b",
    re.IGNORECASE,
)
CURRENCY_RE = re.compile("[" + "".join(re.escape(c) for c in CURRENCY_SYMBOLS) + "]")
PRINTF_POS_RE = re.compile(r"%\d+\$")

ALLOW_MARKER = "compliance-allow:"

# Calls whose string arguments are never user-visible copy (Kotlin / Android).
KT_SKIP_CALL_RE = re.compile(
    r"(?:^|[^\w.])(?:(?:android\.util\.)?Log\.\w+|println|print|"
    r"System\.(?:out|err)\.print(?:ln|f)?|Regex(?:\.fromLiteral)?|"
    r"Pattern\.compile|@Suppress(?:Warnings)?)\s*$"
)

KT_NOTIF_CALL_RE = re.compile(
    r"(?:^|[^\w.])(?:NotificationChannel|NotificationCompat\.Builder|"
    r"Notification\.Builder|setContentTitle|setContentText|setSubText|"
    r"setTicker|bigText|setSummaryText|setContentInfo|setBigContentTitle|"
    r"addAction)\s*$"
)

KT_NOTIF_ASSIGN_RE = re.compile(
    r"\b(?:description|title|body|message|subtitle|name)\s*=\s*|\bval\s+(?:title|body|message|description)\b"
)

KT_NOTIF_MARKER_RE = re.compile(
    r"\b(?:NotificationCompat|Notification\.Builder|NotificationChannel)\b"
)

# Swift non-UI logging / regex calls.
SWIFT_SKIP_CALL_RE = re.compile(
    r"(?:^|[^\w.])(?:print|debugPrint|NSLog|os_log|NSRegularExpression|Regex|"
    r"logger\.\w+)\s*$"
)

# Go non-UI logging / regex calls and user-facing copy contexts.
GO_SKIP_CALL_RE = re.compile(
    r"(?:^|[^\w.])(?:log\.\w+|slog\.\w+|fmt\.Print(?:ln|f)?|"
    r"regexp\.(?:Must)?Compile(?:POSIX)?)\s*$"
)
GO_USER_FACING_RE = re.compile(
    r"\b(?:Title|Body|Message|Subject|Text|Label|Description|Subtitle)\s*:|"
    r"\b(?:writeJSONError|writeError|http\.Error|sendPush|NewNotification|notify\w*)\s*\("
)

XML_COMMENT_RE = re.compile(r"<!--.*?-->", re.DOTALL)
XML_ENTRY_RE = re.compile(r"<(?:string|item)\b[^>]*>(.*?)</(?:string|item)>", re.DOTALL)
HTML_STRIP_BLOCKS_RE = re.compile(r"<(?:script|style)\b[^>]*>.*?</(?:script|style)>", re.IGNORECASE | re.DOTALL)
HTML_TAG_RE = re.compile(r"<[^>]+>", re.DOTALL)


@dataclass(frozen=True)
class Violation:
    rel_path: str
    line: int
    term: str
    snippet: str

    def format(self) -> str:
        return f"{self.rel_path}:{self.line}: [{self.term}] {self.snippet}"


@dataclass(frozen=True)
class StringSpan:
    line: int
    text: str
    call_stack: Tuple[str, ...]
    raw_line: str
    is_raw: bool = False


def _replace_non_newlines(match: re.Match[str]) -> str:
    return "".join("\n" if ch == "\n" else " " for ch in match.group(0))


def _line_number(content: str, offset: int) -> int:
    return content.count("\n", 0, offset) + 1


def _sanitize_kotlin_string_for_currency(text: str, is_raw: bool) -> str:
    """Mask Kotlin string interpolation (`$name`, `${expr}`) and printf `%1$s`.

    Literal escaped dollars (`\\$`) in normal strings are preserved as `$` so
    strings like `"W\\$SD"` or `"\\$9.99"` are still inspected.
    """
    out: List[str] = []
    i = 0
    n = len(text)
    while i < n:
        ch = text[i]
        if ch == "\\" and not is_raw and i + 1 < n:
            nxt = text[i + 1]
            if nxt == "$":
                out.append("$")
                i += 2
                continue
            out.append("  ")
            i += 2
            continue
        if ch == "$" and i + 1 < n:
            nxt = text[i + 1]
            if nxt == "{":
                # Skip `${...}` interpolation expression (simple brace tracking).
                depth = 1
                j = i + 2
                while j < n and depth > 0:
                    if text[j] == "\n":
                        out.append("\n")
                    elif text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                    j += 1
                i = j
                continue
            if nxt.isalpha() or nxt == "_":
                j = i + 2
                while j < n and (text[j].isalnum() or text[j] == "_"):
                    j += 1
                i = j
                continue
        out.append(ch)
        i += 1
    sanitized = "".join(out)
    return PRINTF_POS_RE.sub("%", sanitized)


def _find_blocked_terms(
    text: str,
    *,
    kotlin_string: bool = False,
    is_raw: bool = False,
) -> List[Tuple[int, str]]:
    """Return list of (line_offset_0based, matched_term) within `text`."""
    hits: List[Tuple[int, str]] = []
    seen: set[Tuple[int, str]] = set()

    # Check word terms against the unescaped/interpolated text.
    word_text = text
    if kotlin_string:
        # Remove `${...}` / `$ident` only so `$chips` doesn't pollute word checks
        # while keeping surrounding text intact.
        word_text = _sanitize_kotlin_string_for_currency(text, is_raw=is_raw)
    for m in WORD_TERM_RE.finditer(word_text):
        lo = word_text.count("\n", 0, m.start())
        term = m.group(0).lower()
        key = (lo, term)
        if key not in seen:
            seen.add(key)
            hits.append(key)

    currency_text = (
        _sanitize_kotlin_string_for_currency(text, is_raw=is_raw)
        if kotlin_string
        else PRINTF_POS_RE.sub("%", text)
    )
    for m in CURRENCY_RE.finditer(currency_text):
        lo = currency_text.count("\n", 0, m.start())
        term = m.group(0)
        key = (lo, term)
        if key not in seen:
            seen.add(key)
            hits.append(key)

    return hits


def _extract_c_style_strings(
    content: str,
    *,
    nested_block_comments: bool,
    triple_quotes: bool,
) -> Iterator[StringSpan]:
    """Extract string literals from Kotlin/Swift/Go source while skipping comments.

    Tracks enclosing call names on a paren stack so callers can skip Log/Regex/print.
    """
    lines = content.splitlines()
    n = len(content)
    i = 0
    line = 1
    call_stack: List[str] = []

    def _get_call_header(pos: int) -> str:
        # Walk backwards over whitespace to capture identifier chain before `(`.
        end = pos
        while end > 0 and content[end - 1] in " \t":
            end -= 1
        start = end
        while start > 0 and (content[start - 1].isalnum() or content[start - 1] in "_.@"):
            start -= 1
        return content[start:end]

    while i < n:
        ch = content[i]

        if ch == "\n":
            line += 1
            i += 1
            continue

        # Line comment //
        if ch == "/" and i + 1 < n and content[i + 1] == "/":
            end = content.find("\n", i + 2)
            if end == -1:
                break
            i = end
            continue

        # Block comment /* ... */
        if ch == "/" and i + 1 < n and content[i + 1] == "*":
            depth = 1
            i += 2
            while i < n and depth > 0:
                if content[i] == "\n":
                    line += 1
                    i += 1
                elif nested_block_comments and content[i] == "/" and i + 1 < n and content[i + 1] == "*":
                    depth += 1
                    i += 2
                elif content[i] == "*" and i + 1 < n and content[i + 1] == "/":
                    depth -= 1
                    i += 2
                else:
                    i += 1
            continue

        # Track paren stack for call attribution.
        if ch == "(":
            call_stack.append(_get_call_header(i))
            i += 1
            continue
        if ch == ")":
            if call_stack:
                call_stack.pop()
            i += 1
            continue

        # Char literal (Kotlin/Go) — skip so '"' doesn't start a string.
        if ch == "'":
            i += 1
            while i < n:
                if content[i] == "\\":
                    if i + 1 < n and content[i + 1] == "\n":
                        line += 1
                    i += 2
                    continue
                if content[i] == "'":
                    i += 1
                    break
                if content[i] == "\n":
                    line += 1
                    i += 1
                    break
                i += 1
            continue

        # Triple-quoted raw string """...""" (Kotlin/Swift)
        if triple_quotes and content.startswith('"""', i):
            start_line = line
            i += 3
            start = i
            while i < n:
                if content.startswith('"""', i):
                    # Consume extra quotes (Kotlin allows """"foo"""").
                    q_end = i
                    while q_end < n and content[q_end] == '"':
                        q_end += 1
                    literal = content[start : q_end - 3]
                    raw_line = lines[start_line - 1].strip() if 0 <= start_line - 1 < len(lines) else ""
                    yield StringSpan(
                        line=start_line,
                        text=literal,
                        call_stack=tuple(call_stack),
                        raw_line=raw_line,
                        is_raw=True,
                    )
                    i = q_end
                    break
                if content[i] == "\n":
                    line += 1
                i += 1
            continue

        # Backtick raw string literal (Go)
        if ch == "`" and not triple_quotes:
            start_line = line
            i += 1
            start = i
            while i < n and content[i] != "`":
                if content[i] == "\n":
                    line += 1
                i += 1
            literal = content[start:i]
            raw_line = lines[start_line - 1].strip() if 0 <= start_line - 1 < len(lines) else ""
            yield StringSpan(
                line=start_line,
                text=literal,
                call_stack=tuple(call_stack),
                raw_line=raw_line,
                is_raw=True,
            )
            i += 1
            continue

        # Standard double-quoted string literal "..."
        if ch == '"':
            start_line = line
            i += 1
            start = i
            while i < n:
                c = content[i]
                if c == "\\":
                    if i + 1 < n and content[i + 1] == "\n":
                        line += 1
                    i += 2
                    continue
                if c == '"':
                    literal = content[start:i]
                    raw_line = lines[start_line - 1].strip() if 0 <= start_line - 1 < len(lines) else ""
                    yield StringSpan(
                        line=start_line,
                        text=literal,
                        call_stack=tuple(call_stack),
                        raw_line=raw_line,
                        is_raw=False,
                    )
                    i += 1
                    break
                if c == "\n":
                    line += 1
                i += 1
            continue

        i += 1


def _snippet_for_line(lines: Sequence[str], line_no: int) -> str:
    if 1 <= line_no <= len(lines):
        s = lines[line_no - 1].strip()
        return s if len(s) <= 200 else s[:197] + "..."
    return ""


def _line_allowed(lines: Sequence[str], line_no: int) -> bool:
    return 1 <= line_no <= len(lines) and ALLOW_MARKER in lines[line_no - 1]


def scan_strings_xml(path: Path, root: Path) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    stripped = XML_COMMENT_RE.sub(_replace_non_newlines, content)
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []

    for match in XML_ENTRY_RE.finditer(stripped):
        start_line = _line_number(stripped, match.start(1))
        inner = html.unescape(match.group(1))
        for offset, term in _find_blocked_terms(inner):
            line_no = start_line + offset
            if _line_allowed(lines, line_no) or _line_allowed(lines, start_line):
                continue
            violations.append(Violation(rel, line_no, term, _snippet_for_line(lines, line_no)))
    return violations


def scan_android_kotlin(path: Path, root: Path, *, notif_only: bool) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []

    for span in _extract_c_style_strings(content, nested_block_comments=True, triple_quotes=True):
        if any(KT_SKIP_CALL_RE.search(frame) for frame in span.call_stack):
            continue
        if notif_only:
            in_notif_call = any(KT_NOTIF_CALL_RE.search(frame) for frame in span.call_stack)
            in_notif_assign = bool(KT_NOTIF_ASSIGN_RE.search(span.raw_line))
            if not (in_notif_call or in_notif_assign):
                continue
        for offset, term in _find_blocked_terms(span.text, kotlin_string=True, is_raw=span.is_raw):
            line_no = span.line + offset
            if _line_allowed(lines, line_no) or _line_allowed(lines, span.line):
                continue
            violations.append(Violation(rel, line_no, term, _snippet_for_line(lines, line_no)))
    return violations


def scan_android(root: Path) -> List[Violation]:
    violations: List[Violation] = []
    scanned_kt: set[Path] = set()

    res_dir = root / "app" / "src" / "main" / "res"
    if res_dir.is_dir():
        for xml_path in sorted(res_dir.glob("values*/strings.xml")):
            violations.extend(scan_strings_xml(xml_path, root))

    kt_dir = root / "app" / "src" / "main" / "kotlin"
    if kt_dir.is_dir():
        for kt_path in sorted(kt_dir.glob("**/ui/**/*.kt")):
            scanned_kt.add(kt_path.resolve())
            violations.extend(scan_android_kotlin(kt_path, root, notif_only=False))

        for kt_path in sorted(kt_dir.rglob("*.kt")):
            if kt_path.resolve() in scanned_kt:
                continue
            rel_posix = kt_path.relative_to(kt_dir).as_posix()
            text = kt_path.read_text(encoding="utf-8", errors="replace")
            if "/notifications/" in f"/{rel_posix}" or KT_NOTIF_MARKER_RE.search(text):
                violations.extend(scan_android_kotlin(kt_path, root, notif_only=True))

    return violations


def _scan_ios_strings(path: Path, root: Path) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []
    pair_re = re.compile(r'"(?:\\.|[^"\\])*"\s*=\s*"((?:\\.|[^"\\])*)"\s*;', re.DOTALL)
    # Remove comments preserving line numbers.
    no_comments = re.sub(r"//[^\n]*|/\*.*?\*/", _replace_non_newlines, content, flags=re.DOTALL)
    for m in pair_re.finditer(no_comments):
        start_line = _line_number(no_comments, m.start(1))
        for offset, term in _find_blocked_terms(m.group(1)):
            line_no = start_line + offset
            if _line_allowed(lines, line_no) or _line_allowed(lines, start_line):
                continue
            violations.append(Violation(rel, line_no, term, _snippet_for_line(lines, line_no)))
    return violations


def _scan_ios_xcstrings(path: Path, root: Path) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []
    try:
        data = json.loads(content)
    except json.JSONDecodeError:
        return violations

    def _find_line(val: str) -> int:
        needle = json.dumps(val, ensure_ascii=False)
        for idx, raw in enumerate(lines, 1):
            if needle in raw or val in raw:
                return idx
        return 1

    strings_map = data.get("strings")
    if isinstance(strings_map, dict):
        for entry in strings_map.values():
            if not isinstance(entry, dict):
                continue
            locs = entry.get("localizations")
            if not isinstance(locs, dict):
                continue
            for loc in locs.values():
                if not isinstance(loc, dict):
                    continue
                unit = loc.get("stringUnit")
                if isinstance(unit, dict) and isinstance(unit.get("value"), str):
                    val = unit["value"]
                    line_no = _find_line(val)
                    if _line_allowed(lines, line_no):
                        continue
                    for _, term in _find_blocked_terms(val):
                        violations.append(Violation(rel, line_no, term, _snippet_for_line(lines, line_no)))
    return violations


def _scan_ios_swift(path: Path, root: Path) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []

    for span in _extract_c_style_strings(content, nested_block_comments=True, triple_quotes=True):
        if any(SWIFT_SKIP_CALL_RE.search(frame) for frame in span.call_stack):
            continue
        for offset, term in _find_blocked_terms(span.text):
            line_no = span.line + offset
            if _line_allowed(lines, line_no) or _line_allowed(lines, span.line):
                continue
            violations.append(Violation(rel, line_no, term, _snippet_for_line(lines, line_no)))
    return violations


def scan_ios(root: Path) -> List[Violation]:
    violations: List[Violation] = []
    skip_dirs = {".git", ".build", "DerivedData", "Pods", "Carthage", "build"}

    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = sorted(d for d in dirnames if d not in skip_dirs)
        base = Path(dirpath)
        for fname in sorted(filenames):
            p = base / fname
            rel_parts = p.relative_to(root).parts
            if any(part.endswith("Tests") or part == "Tests" for part in rel_parts):
                continue
            if fname.endswith(".strings"):
                violations.extend(_scan_ios_strings(p, root))
            elif fname.endswith(".xcstrings"):
                violations.extend(_scan_ios_xcstrings(p, root))
            elif fname.endswith(".swift"):
                in_ui_dir = any(part in {"Views", "UI", "Screens"} for part in rel_parts)
                ui_name = fname.endswith(("View.swift", "Screen.swift", "Sheet.swift", "Overlay.swift"))
                if in_ui_dir or ui_name:
                    violations.extend(_scan_ios_swift(p, root))
                else:
                    text = p.read_text(encoding="utf-8", errors="replace")
                    if "UNMutableNotificationContent" in text:
                        violations.extend(_scan_ios_swift(p, root))
    return violations


def _scan_backend_go(path: Path, root: Path) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []

    for span in _extract_c_style_strings(content, nested_block_comments=False, triple_quotes=False):
        if any(GO_SKIP_CALL_RE.search(frame) for frame in span.call_stack):
            continue
        in_user_call = any(GO_USER_FACING_RE.search(frame + "(") for frame in span.call_stack)
        if not (in_user_call or GO_USER_FACING_RE.search(span.raw_line)):
            continue
        for offset, term in _find_blocked_terms(span.text):
            line_no = span.line + offset
            if _line_allowed(lines, line_no) or _line_allowed(lines, span.line):
                continue
            violations.append(Violation(rel, line_no, term, _snippet_for_line(lines, line_no)))
    return violations


def _scan_backend_markup(path: Path, root: Path, *, is_html: bool) -> List[Violation]:
    content = path.read_text(encoding="utf-8", errors="replace")
    lines = content.splitlines()
    rel = path.relative_to(root).as_posix()
    violations: List[Violation] = []

    cleaned = content
    if is_html:
        cleaned = XML_COMMENT_RE.sub(_replace_non_newlines, cleaned)
        cleaned = HTML_STRIP_BLOCKS_RE.sub(_replace_non_newlines, cleaned)
        cleaned = HTML_TAG_RE.sub(_replace_non_newlines, cleaned)
        cleaned = html.unescape(cleaned)

    for idx, line_text in enumerate(cleaned.splitlines(), 1):
        if _line_allowed(lines, idx):
            continue
        for _, term in _find_blocked_terms(line_text):
            violations.append(Violation(rel, idx, term, _snippet_for_line(lines, idx)))
    return violations


def scan_backend(root: Path) -> List[Violation]:
    violations: List[Violation] = []
    skip_dirs = {".git", "vendor", "node_modules", "target", "dist", "build"}

    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = sorted(d for d in dirnames if d not in skip_dirs)
        base = Path(dirpath)
        for fname in sorted(filenames):
            p = base / fname
            rel_parts = p.relative_to(root).parts
            if fname.endswith(".go") and not fname.endswith("_test.go"):
                violations.extend(_scan_backend_go(p, root))
            elif fname.endswith(".html"):
                violations.extend(_scan_backend_markup(p, root, is_html=True))
            elif fname.endswith(".txt") and "templates" in rel_parts:
                violations.extend(_scan_backend_markup(p, root, is_html=False))
    return violations


def scan_repo(repo: str, root: Path) -> List[Violation]:
    if repo == "android":
        return scan_android(root)
    if repo == "ios":
        return scan_ios(root)
    if repo == "backend":
        return scan_backend(root)
    raise ValueError(f"Unsupported repo: {repo}")


def run_self_test() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        base = Path(tmp)

        # Android fixture
        aroot = base / "android"
        (aroot / "app/src/main/res/values").mkdir(parents=True)
        (aroot / "app/src/main/kotlin/com/example/ui/home").mkdir(parents=True)
        (aroot / "app/src/main/kotlin/com/example/notifications").mkdir(parents=True)

        (aroot / "app/src/main/res/values/strings.xml").write_text(
            """<resources>
    <string name="app_name">Ace Kicker</string>
    <string name="fmt_ok">Welcome %1$s (%2$d chips)</string>
    <string name="bad_rake">Zero rake games</string>
    <string name="bad_currency">Buy in for &#36;10</string>
    <string name="allowed_price">Host pack $9.99</string> <!-- compliance-allow: fallback IAP -->
    <!-- <string name="commented">deposit cashout</string> -->
</resources>
""",
            encoding="utf-8",
        )
        (aroot / "app/src/main/kotlin/com/example/ui/home/HomeScreen.kt").write_text(
            """package com.example.ui.home
import android.util.Log
fun Home(name: String, chips: Long) {
    // comment with rake and real-money should be ignored
    /* nested /* deposit */ payout */
    Log.d("Home", "agent deposit $chips")
    println("cashout union")
    val re = Regex("^[A-Z]+$")
    Text("Hello $name! You have ${chips} chips.")
    Text("No lower power allowed")
    Text("Instant cash out available")
    Text("Price $9.99") // compliance-allow: fallback IAP price
    Text("W\\$SD")
}
""",
            encoding="utf-8",
        )
        (aroot / "app/src/main/kotlin/com/example/notifications/PushMgr.kt").write_text(
            """package com.example.notifications
fun setup() {
    NotificationChannel("id", "Ledger Updates", 1).apply {
        description = "Weekly settlements and debts"
    }
    val x = mapOf("payout" to 1)
}
""",
            encoding="utf-8",
        )

        a_hits = scan_repo("android", aroot)
        a_keys = {(v.rel_path, v.line, v.term) for v in a_hits}
        expected_android = {
            ("app/src/main/res/values/strings.xml", 4, "rake"),
            ("app/src/main/res/values/strings.xml", 5, "$"),
            ("app/src/main/kotlin/com/example/ui/home/HomeScreen.kt", 11, "cash out"),
            ("app/src/main/kotlin/com/example/ui/home/HomeScreen.kt", 13, "$"),
            ("app/src/main/kotlin/com/example/notifications/PushMgr.kt", 4, "settlements"),
            ("app/src/main/kotlin/com/example/notifications/PushMgr.kt", 4, "debts"),
        }
        assert a_keys == expected_android, f"Android self-test mismatch:\n got:      {sorted(a_keys)}\n expected: {sorted(expected_android)}"

        # iOS fixture
        iroot = base / "ios"
        (iroot / "Views").mkdir(parents=True)
        (iroot / "en.lproj").mkdir(parents=True)
        (iroot / "Tests").mkdir(parents=True)
        (iroot / "en.lproj/Localizable.strings").write_text(
            '"ok_key" = "Play %1$@ now";\n"bad_key" = "Withdraw ₹500";\n',
            encoding="utf-8",
        )
        (iroot / "Views/LobbyView.swift").write_text(
            'print("rake")\nText("Owed 5 USD")\nText("$9.99") // compliance-allow: StoreKit\n',
            encoding="utf-8",
        )
        (iroot / "Tests/LobbyViewTests.swift").write_text('Text("rake deposit")\n', encoding="utf-8")
        i_hits = scan_repo("ios", iroot)
        i_keys = {(v.rel_path, v.line, v.term) for v in i_hits}
        expected_ios = {
            ("en.lproj/Localizable.strings", 2, "withdraw"),
            ("en.lproj/Localizable.strings", 2, "₹"),
            ("Views/LobbyView.swift", 2, "owed"),
            ("Views/LobbyView.swift", 2, "usd"),
        }
        assert i_keys == expected_ios, f"iOS self-test mismatch:\n got:      {sorted(i_keys)}\n expected: {sorted(expected_ios)}"

        # Backend fixture
        broot = base / "backend"
        (broot / "templates").mkdir(parents=True)
        (broot / "push.go").write_text(
            'package p\nfunc f() {\nlog.Printf("rake")\nmsg := Msg{Title: "Cash-out ready", Body: "UPI ok"}\n}\n',
            encoding="utf-8",
        )
        (broot / "push_test.go").write_text('msg := Msg{Title: "rake"}\n', encoding="utf-8")
        (broot / "templates/mail.html").write_text(
            '<html><style>.x{content:"$"}</style><body><!-- rake --><p>Real-money €10</p></body></html>\n',
            encoding="utf-8",
        )
        b_hits = scan_repo("backend", broot)
        b_keys = {(v.rel_path, v.line, v.term) for v in b_hits}
        expected_backend = {
            ("push.go", 4, "cash-out"),
            ("push.go", 4, "upi"),
            ("templates/mail.html", 1, "real-money"),
            ("templates/mail.html", 1, "€"),
        }
        assert b_keys == expected_backend, f"Backend self-test mismatch:\n got:      {sorted(b_keys)}\n expected: {sorted(expected_backend)}"

    print("lint_compliance_copy self-test: PASSED (android, ios, backend)")
    return 0


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Lint user-visible compliance copy.")
    parser.add_argument("--repo", choices=("android", "backend", "ios"), help="Repository layout to scan.")
    parser.add_argument(
        "--root",
        type=Path,
        default=Path(__file__).resolve().parent.parent,
        help="Repository root directory (defaults to parent of scripts/).",
    )
    parser.add_argument("--self-test", action="store_true", help="Run built-in unit self-tests.")
    args = parser.parse_args(argv)

    if args.self_test:
        rc = run_self_test()
        if not args.repo:
            return rc
        if rc != 0:
            return rc

    if not args.repo:
        parser.error("--repo is required unless --self-test is specified.")

    root = args.root.resolve()
    violations = scan_repo(args.repo, root)
    for v in violations:
        print(v.format())

    if violations:
        print(f"Found {len(violations)} compliance copy violation(s) in {args.repo}.", file=sys.stderr)
        return 1
    print(f"Compliance copy lint passed ({args.repo}): 0 violations.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

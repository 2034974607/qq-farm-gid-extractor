"""Static wiring checks for history-row interactions (not Android gesture tests).

Run with:
    python3 -m unittest discover -s tests -p 'test_history_interactions.py'

Set FRIENDHAR_MAIN_ACTIVITY_SOURCE to inspect another MainActivity.java, e.g. the
published 1.1.8 source, and verify that the regression checks fail there.
"""
import os
import re
import unittest
from pathlib import Path


DEFAULT_SOURCE = (Path(__file__).resolve().parents[1]
                  / "src/app/offline/friendhar/MainActivity.java")
SOURCE = Path(os.environ.get("FRIENDHAR_MAIN_ACTIVITY_SOURCE", DEFAULT_SOURCE))


def _java_block(source, signature):
    """Return the brace-balanced Java block following a regex signature."""
    match = re.search(signature, source, re.MULTILINE)
    if not match:
        raise AssertionError("Java declaration not found: " + signature)
    opening = source.find("{", match.end())
    if opening < 0:
        raise AssertionError("Java block not found after: " + signature)

    depth = 0
    state = "code"
    i = opening
    while i < len(source):
        char = source[i]
        nxt = source[i + 1] if i + 1 < len(source) else ""
        if state == "code":
            if char == "/" and nxt == "/":
                state = "line_comment"
                i += 1
            elif char == "/" and nxt == "*":
                state = "block_comment"
                i += 1
            elif char == '"':
                state = "string"
            elif char == "'":
                state = "char"
            elif char == "{":
                depth += 1
            elif char == "}":
                depth -= 1
                if depth == 0:
                    return source[opening:i + 1]
        elif state == "line_comment":
            if char == "\n":
                state = "code"
        elif state == "block_comment":
            if char == "*" and nxt == "/":
                state = "code"
                i += 1
        elif state in ("string", "char"):
            if char == "\\":
                i += 1
            elif (state == "string" and char == '"') or (state == "char" and char == "'"):
                state = "code"
        i += 1
    raise AssertionError("Unclosed Java block after: " + signature)


def _code_only(java):
    """Blank comments and literals so checks only match executable source."""
    out = list(java)
    state = "code"
    i = 0
    while i < len(java):
        char = java[i]
        nxt = java[i + 1] if i + 1 < len(java) else ""
        if state == "code":
            if char == "/" and nxt == "/":
                out[i] = out[i + 1] = " "
                state = "line_comment"
                i += 1
            elif char == "/" and nxt == "*":
                out[i] = out[i + 1] = " "
                state = "block_comment"
                i += 1
            elif char == '"':
                out[i] = " "
                state = "string"
            elif char == "'":
                out[i] = " "
                state = "char"
        elif state == "line_comment":
            if char == "\n":
                state = "code"
            else:
                out[i] = " "
        elif state == "block_comment":
            out[i] = " "
            if char == "*" and nxt == "/":
                out[i + 1] = " "
                state = "code"
                i += 1
        elif state in ("string", "char"):
            out[i] = " "
            if char == "\\" and i + 1 < len(java):
                out[i + 1] = " "
                i += 1
            elif (state == "string" and char == '"') or (state == "char" and char == "'"):
                state = "code"
        i += 1
    return "".join(out)


class HistoryInteractionWiringTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if not SOURCE.is_file():
            raise FileNotFoundError("MainActivity.java not found: {}".format(SOURCE))
        source = SOURCE.read_text(encoding="utf-8")
        cls.page = _code_only(_java_block(source, r"\bprivate\s+LinearLayout\s+buildHistoryPage\s*\("))
        cls.adapter = _code_only(_java_block(source, r"\bclass\s+HistoryAdapter\s+extends\s+BaseAdapter\b"))
        cls.get_view = _code_only(_java_block(cls.adapter, r"\bgetView\s*\("))

    def test_history_page_does_not_depend_on_list_item_callbacks(self):
        self.assertNotRegex(self.page, r"\bsetOnItem(?:Long)?ClickListener\s*\(")
        self.assertRegex(self.page, r"\bsetAdapter\s*\(\s*historyAdapter\s*\)")

    def test_row_short_click_routes_by_selection_mode(self):
        self.assertRegex(self.get_view, r"holder\.container\.setOnClickListener\s*\(")
        self.assertRegex(self.get_view, r"if\s*\(\s*historySelectionMode\s*\)\s*\{?\s*toggleHistorySelection\s*\(\s*record\.id\s*\)")
        self.assertRegex(self.get_view, r"else\s*\{?\s*showHistory\s*\(\s*record\s*\)")

    def test_long_press_begins_selection_for_current_record_and_consumes(self):
        self.assertRegex(self.get_view, r"View\.OnLongClickListener\s+selectOnLongPress\s*=\s*v\s*->\s*\{")
        self.assertRegex(self.get_view, r"(?s)selectOnLongPress\s*=\s*v\s*->\s*\{[^}]*beginHistorySelectionMode\s*\(\s*record\.id\s*\)[^}]*return\s+true\s*;")

    def test_container_copy_and_checkbox_share_the_long_press_action(self):
        for view in ("container", "copy", "selection"):
            with self.subTest(view=view):
                self.assertRegex(self.get_view,
                                 r"holder\.{}\.setOnLongClickListener\s*\(\s*selectOnLongPress\s*\)".format(view))

    def test_copy_short_click_still_copies_current_record(self):
        self.assertRegex(self.get_view,
                         r"holder\.copy\.setOnClickListener\s*\(\s*v\s*->\s*store\.copyIds\s*\(\s*record\.ids\s*,")

    def test_checkbox_listener_is_detached_while_recycled_state_is_reset(self):
        clear = self.get_view.find("holder.selection.setOnCheckedChangeListener(null)")
        checked = self.get_view.find("holder.selection.setChecked(selectedHistoryIds.contains(record.id))")
        attach = self.get_view.find("holder.selection.setOnCheckedChangeListener((button, checked) ->")
        self.assertGreaterEqual(clear, 0, "detach old listener before rebinding")
        self.assertGreaterEqual(checked, 0, "reset checkbox to this record's selection state")
        self.assertGreaterEqual(attach, 0, "attach listener for the current record")
        self.assertLess(clear, checked)
        self.assertLess(checked, attach)
        self.assertRegex(self.get_view, r"toggleHistorySelection\s*\(\s*record\.id\s*\)")

    def test_copy_tooltip_cannot_steal_its_long_press(self):
        self.assertRegex(self.get_view, r"holder\.copy\.setTooltipText\s*\(\s*null\s*\)")

    def test_recycled_row_rebinds_click_and_long_press_for_current_record(self):
        self.assertRegex(self.get_view, r"holder\.container\.setOnClickListener\s*\(")
        self.assertRegex(self.get_view, r"beginHistorySelectionMode\s*\(\s*record\.id\s*\)")
        self.assertRegex(self.get_view, r"holder\.container\.setOnLongClickListener\s*\(\s*selectOnLongPress\s*\)")


if __name__ == "__main__":
    unittest.main()

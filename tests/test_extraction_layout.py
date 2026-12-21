"""Static layout wiring checks for extraction-page scrolling."""
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/app/offline/friendhar/MainActivity.java"


class ExtractionPageScrollTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SOURCE.read_text(encoding="utf-8")

    def test_header_tabs_and_results_share_the_page_scroll_container(self):
        self.assertIn("homePageScroll = new ScrollView(this)", self.source)
        self.assertIn("pageContent.addView(homeHeader", self.source)
        self.assertIn("pageContent.addView(tabs)", self.source)
        self.assertIn("pageContent.addView(content", self.source)
        self.assertIn("homePageScroll.addView(pageContent", self.source)
        self.assertIn("homePage.addView(homePageScroll", self.source)

    def test_results_keep_a_full_viewport_when_page_scrolls(self):
        self.assertIn("homeResultsPane = content", self.source)
        self.assertIn("fitHomeResultsToViewport()", self.source)
        self.assertIn("params.height = height", self.source)

    def test_long_result_lists_keep_independent_scrolling(self):
        self.assertEqual(self.source.count("ListView list = new NestedListView(this)"), 2)
        self.assertIn("canScrollVertically(contentDown ? 1 : -1)", self.source)
        self.assertEqual(self.source.count("passingToPage = true"), 2)
        self.assertEqual(self.source.count("relayPageScroll(pendingEdgeScroll)"), 2)
        self.assertEqual(self.source.count("relayPageScroll(lastTouchY - currentY)"), 2)
        self.assertEqual(self.source.count("super.dispatchTouchEvent(cancel)"), 2)
        self.assertEqual(self.source.count("event.getRawY()"), 4)
        self.assertNotIn("event.getY()", self.source)

    def test_source_cleanup_actions_remain_available_without_collapse(self):
        self.assertIn("content.addView(cleanupHint)", self.source)
        self.assertIn("content.addView(deleteSourceButton", self.source)
        self.assertNotIn("sourceDetailsToggle", self.source)


if __name__ == "__main__":
    unittest.main()

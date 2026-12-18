"""TheSettings popups stay compact: do not let a TV update grow them back."""

import os
import unittest
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "launcher", "app", "src", "main", "res", "layout")
ANDROID = "{http://schemas.android.com/apk/res/android}"


def dp(value):
    return int(value.replace("dp", ""))


def sp(value):
    return float(value.replace("sp", ""))


class PopupCompactTest(unittest.TestCase):
    def test_quick_settings_panel_is_small(self):
        panel = ET.parse(os.path.join(RES, "activity_quick_settings.xml")).getroot()
        self.assertLessEqual(dp(panel.find("LinearLayout").get(ANDROID + "minWidth")), 220)
        self.assertLessEqual(dp(panel.find("LinearLayout").get(ANDROID + "layout_marginEnd")), 40)
        clock = panel.find(".//TextClock")
        self.assertLessEqual(sp(clock.get(ANDROID + "textSize")), 20)

    def test_launcher_settings_activity_is_compact(self):
        root = ET.parse(os.path.join(RES, "activity_launcher_settings.xml")).getroot()
        inner = root.find("LinearLayout")
        self.assertLessEqual(dp(inner.get(ANDROID + "paddingStart")), 44)
        self.assertLessEqual(dp(inner.get(ANDROID + "paddingEnd")), 44)
        self.assertLessEqual(dp(inner.get(ANDROID + "paddingTop")), 24)
        self.assertLessEqual(dp(inner.get(ANDROID + "paddingBottom")), 24)
        self.assertLessEqual(sp(inner.find("TextView").get(ANDROID + "textSize")), 28)


if __name__ == "__main__":
    unittest.main()

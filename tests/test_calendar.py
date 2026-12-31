import unittest

from tools.calendar_export import DEFAULT, expand, export_calendar, verify
import json


class CalendarTest(unittest.TestCase):
    def setUp(self):
        self.template = json.loads(DEFAULT.read_text(encoding="utf8"))

    def test_export_every_slot(self):
        for year, count in ((2027, 1095), (2028, 1098)):
            with self.subTest(year=year):
                plan = expand(self.template, year)
                self.assertEqual(verify(plan, export_calendar(plan)), count)

    def test_monday_first(self):
        plan = expand(self.template, 2029)
        self.assertEqual(plan["days"]["2029-01-01"], self.template["week"][0])
        self.assertEqual(plan["days"]["2029-01-07"], self.template["week"][6])

    def test_truncated_week(self):
        self.template["week"].pop()
        with self.assertRaises(ValueError):
            expand(self.template, 2029)

"""Expand a DayGuide weekly template to an offline iCalendar file."""
import argparse
import json
from collections import Counter
from datetime import datetime, timedelta, timezone
from pathlib import Path

from dateutil.rrule import DAILY, rrule
from icalendar import Alarm, Calendar, Event

ROOT = Path(__file__).resolve().parents[1]
DEFAULT = ROOT / "app/src/weekly/assets/plan.json"


def expand(template, year):
    if len(template["week"]) != 7 or len(template["times"]) != 3:
        raise ValueError("Expected seven weekdays and three time slots")
    for entry in template["week"]:
        if len(entry["tasks"]) != 3:
            raise ValueError("Expected three tasks per day")
    dates = rrule(DAILY, dtstart=datetime(year, 1, 1), until=datetime(year, 12, 31))
    return {
        "times": template["times"],
        "days": {d.date().isoformat(): template["week"][d.weekday()] for d in dates},
    }


def export_calendar(plan):
    year = min(plan["days"])[:4]
    cal = Calendar()
    cal.add("prodid", f"-//NewRain//DayGuide {year}//ZH")
    cal.add("version", "2.0")
    cal.add("x-wr-calname", f"牵引日程 {year}")
    # 相同的提醒合并为循环事件，保留单独的月末节点。
    groups = {}
    for date, day in plan["days"].items():
        for slot, (title, tip) in enumerate(day["tasks"]):
            start = datetime.fromisoformat(date + "T" + plan["times"][slot])
            groups.setdefault((slot, title, tip), []).append(start)
    stamp = datetime.now(timezone.utc)
    for (slot, title, tip), times in groups.items():
        event = Event()
        event.add("uid", f"dayguide-{times[0]:%Y%m%d}-{slot}@newrain.local")
        event.add("dtstamp", stamp)
        event.add("dtstart", times[0])
        event.add("dtend", times[0] + timedelta(minutes=(20, 20, 5)[slot]))
        if len(times) > 1:
            event.add("rdate", times[1:])
        event.add("summary", title)
        event.add("description", tip)
        event.add("transp", "TRANSPARENT")
        alarm = Alarm()
        alarm.add("action", "DISPLAY")
        alarm.add("trigger", timedelta(0))
        alarm.add("description", tip)
        event.add_component(alarm)
        cal.add_component(event)
    return cal.to_ical()


def verify(plan, raw):
    expected = Counter(
        (datetime.fromisoformat(date + "T" + plan["times"][slot]), title, tip)
        for date, day in plan["days"].items()
        for slot, (title, tip) in enumerate(day["tasks"])
    )
    actual = Counter()
    for event in Calendar.from_ical(raw).walk("VEVENT"):
        starts = [event.decoded("dtstart")]
        if "RDATE" in event:
            starts.extend(v.dt for v in event["RDATE"].dts)
        alarms = event.walk("VALARM")
        if len(alarms) != 1 or alarms[0].decoded("trigger") != timedelta(0):
            raise ValueError("Missing on-time reminder")
        for start in starts:
            actual[start, str(event["summary"]), str(event["description"])] += 1
    if actual != expected:
        raise ValueError("Round-trip calendar mismatch")
    return actual.total()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--year", type=int, default=datetime.now().year)
    parser.add_argument("--template", type=Path, default=DEFAULT)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    plan = expand(json.loads(args.template.read_text("utf8")), args.year)
    raw = export_calendar(plan)
    count = verify(plan, raw)
    output = args.output or ROOT / "exports" / f"DayGuide-{args.year}.ics"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(raw)
    print(f"{output.name}: {count} reminders")


if __name__ == "__main__":
    main()

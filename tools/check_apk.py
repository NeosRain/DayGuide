"""Check that both public Android artifacts contain just the shared week."""
import json
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
ASSET = "assets/plan.json"
WEEK = ROOT / "app/src/weekly" / ASSET


def main():
    weekly = WEEK.read_bytes()
    template = json.loads(weekly)
    if set(template) != {"times", "week"} or len(template["week"]) != 7:
        raise SystemExit("Public assets must contain one weekly template")
    for path in ("debug/app-debug.apk", "release/app-release-unsigned.apk"):
        with ZipFile(ROOT / "app/build/outputs/apk" / path) as apk:
            assets = [item for item in apk.namelist() if item.startswith("assets/")]
            if assets != [ASSET] or apk.read(ASSET) != weekly:
                raise SystemExit(f"Unexpected assets in {path}")
        print(f"{path} OK")


if __name__ == "__main__":
    main()

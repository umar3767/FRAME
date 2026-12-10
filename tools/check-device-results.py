"""Check named AndroidJUnitRunner terminal statuses from am instrument -r."""

from pathlib import Path
import re
import sys


def verify(report, baseline):
    completed = set()
    fields = {}
    for line in report.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            key, _, value = line.removeprefix("INSTRUMENTATION_STATUS: ").partition("=")
            fields[key] = value
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            code = int(line.split(": ", 1)[1])
            if code <= 0:
                name = fields.get("class", "") + "#" + fields.get("test", "")
                if code != 0 or not all(name.split("#")) or name in completed:
                    raise ValueError(f"Unexpected terminal status for {name}: {code}")
                completed.add(name)
            fields.clear()

    missing = baseline - completed
    if missing:
        raise ValueError("Missing passing scenarios: " + ", ".join(sorted(missing)))
    if not re.search(rf"^OK \({len(completed)} tests?\)$", report, re.MULTILINE):
        raise ValueError("JUnit summary does not match named completions")
    for name in sorted(completed):
        print("PASS", name)


if __name__ == "__main__":
    report, *manifests = sys.argv[1:]
    if not manifests:
        raise SystemExit("Expected at least one scenario manifest")
    required = {name for path in manifests for name in Path(path).read_text().splitlines() if name}
    verify(Path(report).read_text(), required)

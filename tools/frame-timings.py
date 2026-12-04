"""Summarize real Android HWUI frames from twenty installed-app tab transitions."""
import csv
import io
import json
import math
import sys
from pathlib import Path


def summarize(directory):
    samples = {}
    for index in range(10):
        dump = (directory / f"frames-{index}.txt").read_text()
        blocks = dump.split("---PROFILEDATA---")[1::2]
        count_before = len(samples)
        for block in blocks:
            for row in csv.DictReader(io.StringIO(block.strip())):
                if row.get("Flags") != "0":
                    continue
                start = int(row["IntendedVsync"])
                end = int(row["FrameCompleted"])
                deadline = int(row["FrameDeadline"])
                if 0 < start < end < 2**63 - 1 and start < deadline:
                    samples[(start, end)] = ((end - start) / 1e6, (end - deadline) / 1e6)
        if len(samples) == count_before:
            raise ValueError(f"Missing valid frames for transition pair {index + 1}")
    durations = sorted(duration for duration, _ in samples.values())
    overruns = sorted(overrun for _, overrun in samples.values())
    return {
        "transitions": 20,
        "sampled_frames": len(durations),
        "p50_ms": round(durations[math.ceil(.50 * len(durations)) - 1], 2),
        "p95_ms": round(durations[math.ceil(.95 * len(durations)) - 1], 2),
        "p95_frame_overrun_ms": round(overruns[math.ceil(.95 * len(overruns)) - 1], 2),
        "missed_frame_deadline": sum(overrun > 0 for overrun in overruns),
        "frozen_over_700ms": sum(ms > 700 for ms in durations),
    }


if __name__ == "__main__":
    print(json.dumps(summarize(Path(sys.argv[1])), indent=2))

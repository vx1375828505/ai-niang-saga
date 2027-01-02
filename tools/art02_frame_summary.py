"""Summarize one unrecorded libGDX walk from debug-only Android log markers."""
import math
import sys
from pathlib import Path


def summarize(lines):
    started = finished = False
    frames = []
    for line in lines:
        fields = line.split()
        if fields == ["walk-begin"]:
            started = True
            frames = []
        elif fields == ["walk-end"] and started:
            finished = True
            break
        elif started and fields[:1] == ["frame"] and len(fields) == 3:
            frames.append((int(fields[1]), int(fields[2])))
    if not finished or len(frames) < 2:
        raise ValueError("missing walk markers or too few libGDX samples")
    gaps = [(b[0] - a[0]) / 1e6 for a, b in zip(frames, frames[1:])]
    if min(gaps) <= 0 or any(cost < 0 for _, cost in frames):
        raise ValueError("invalid frame clock")
    duration = sum(gaps) / 1000
    ordered = sorted(gaps)
    p95 = ordered[math.ceil(0.95 * len(gaps)) - 1]
    return (f"libGDX unrecorded emulator walk: frames={len(frames)} seconds={duration:.3f} "
            f"callback_fps={len(gaps) / duration:.2f} interval_p95_ms={p95:.2f} "
            f"interval_max_ms={max(gaps):.2f} "
            f"render_mean_ms={sum(cost for _, cost in frames) / len(frames) / 1e6:.2f}")


if __name__ == "__main__":
    print(summarize(Path(sys.argv[1]).read_text().splitlines()))

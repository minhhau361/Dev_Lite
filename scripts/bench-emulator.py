#!/usr/bin/env python3
"""Run real runtime benchmarks (Cold Start, PSS RAM, Frame Jank) on an attached Android emulator."""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import time
from pathlib import Path


def run(cmd: list[str], check: bool = False) -> str:
    proc = subprocess.run(cmd, capture_output=True, text=True, check=check)
    return (proc.stdout or "") + "\n" + (proc.stderr or "")


def parse_total_time_ms(output: str) -> int:
    m = re.search(r"TotalTime:\s*(\d+)", output)
    if m:
        return int(m.group(1))
    m = re.search(r"WaitTime:\s*(\d+)", output)
    return int(m.group(1)) if m else -1


def parse_pss_mb(output: str) -> float:
    m = re.search(r"TOTAL PSS:\s*(\d+)", output)
    if not m:
        m = re.search(r"TOTAL\s+(\d+)", output)
    return round(int(m.group(1)) / 1024.0, 2) if m else -1.0


def parse_gfx(output: str) -> tuple[int, int, float]:
    total_m = re.search(r"Total frames rendered:\s*(\d+)", output)
    jank_m = re.search(r"Janky frames:\s*(\d+)\s*\(([\d.]+)%\)", output)
    total = int(total_m.group(1)) if total_m else 0
    jank = int(jank_m.group(1)) if jank_m else 0
    pct = float(jank_m.group(2)) if jank_m else 0.0
    return total, jank, pct


def benchmark_apk(label: str, apk_path: str, package: str, component: str) -> dict:
    try:
        run(["adb", "install", "-r", "-t", apk_path], check=True)
        run(["adb", "shell", "pm", "grant", package, "android.permission.POST_NOTIFICATIONS"])

        # Measure 3 cold starts and take median
        starts = []
        for _ in range(3):
            run(["adb", "shell", "am", "force-stop", package])
            time.sleep(1.0)
            out = run(["adb", "shell", "am", "start", "-W", "-n", component])
            ms = parse_total_time_ms(out)
            if ms > 0:
                starts.append(ms)
            time.sleep(2.5)
        cold_ms = sorted(starts)[len(starts) // 2] if starts else -1

        # Reset gfx stats, interact lightly, collect frame & RAM stats
        run(["adb", "shell", "dumpsys", "gfxinfo", package, "reset"])
        time.sleep(0.5)
        for _ in range(6):
            run(["adb", "shell", "input", "swipe", "540", "1400", "540", "700", "220"])
            time.sleep(0.25)
            run(["adb", "shell", "input", "swipe", "540", "700", "540", "1400", "220"])
            time.sleep(0.25)
        time.sleep(1.0)

        mem_out = run(["adb", "shell", "dumpsys", "meminfo", package])
        pss_mb = parse_pss_mb(mem_out)

        gfx_out = run(["adb", "shell", "dumpsys", "gfxinfo", package])
        total_frames, janky_frames, jank_pct = parse_gfx(gfx_out)

        run(["adb", "shell", "am", "force-stop", package])
        return {
            "ok": True,
            "label": label,
            "package": package,
            "cold_start_ms": cold_ms,
            "cold_start_samples": starts,
            "pss_mb": pss_mb,
            "total_frames": total_frames,
            "janky_frames": janky_frames,
            "jank_pct": jank_pct,
        }
    except Exception as exc:
        return {
            "ok": False,
            "label": label,
            "package": package,
            "error": str(exc),
        }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--native-apk", required=True)
    parser.add_argument("--hybrid-apk", required=True)
    parser.add_argument("--webview-apk", required=True)
    parser.add_argument("--out", default="bench-emulator.json")
    args = parser.parse_args()

    results = [
        benchmark_apk(
            "1. Native Kotlin (Compose)",
            args.native_apk,
            "com.duyundz.testlogic.lite",
            "com.duyundz.testlogic.lite/.MainActivity",
        ),
        benchmark_apk(
            "2. Kotlin + WebView (Hybrid)",
            args.hybrid_apk,
            "com.duyundz.testlogic.lite.hybrid",
            "com.duyundz.testlogic.lite.hybrid/.MainActivity",
        ),
        benchmark_apk(
            "3. Pure WebView (React Bundle)",
            args.webview_apk,
            "com.duyundz.testlogic.lite.webview",
            "com.duyundz.testlogic.lite.webview/.MainActivity",
        ),
    ]

    payload = {"ok": True, "results": results}
    Path(args.out).write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(payload, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()

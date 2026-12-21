#!/usr/bin/env python3
"""Compare 3 TestLogic Android APKs (Native Kotlin, Kotlin+WebView Hybrid, Pure WebView)."""

from __future__ import annotations

import argparse
import json
import zipfile
from pathlib import Path


def inspect_apk(path: Path) -> dict:
    if not path.exists():
        return {"exists": False, "path": str(path)}

    file_size = path.stat().st_size
    dex_bytes = 0
    dex_count = 0
    assets_bytes = 0
    assets_count = 0
    res_bytes = 0
    lib_bytes = 0
    total_uncompressed = 0
    entry_count = 0

    with zipfile.ZipFile(path, "r") as zf:
        for info in zf.infolist():
            entry_count += 1
            size = info.file_size
            total_uncompressed += size
            name = info.filename
            if name.startswith("classes") and name.endswith(".dex"):
                dex_bytes += size
                dex_count += 1
            elif name.startswith("assets/"):
                assets_bytes += size
                assets_count += 1
            elif name.startswith("res/"):
                res_bytes += size
            elif name.startswith("lib/"):
                lib_bytes += size

    return {
        "exists": True,
        "path": str(path),
        "apk_bytes": file_size,
        "apk_mb": round(file_size / (1024 * 1024), 2),
        "apk_kb": round(file_size / 1024, 1),
        "uncompressed_mb": round(total_uncompressed / (1024 * 1024), 2),
        "dex_kb": round(dex_bytes / 1024, 1),
        "dex_count": dex_count,
        "assets_kb": round(assets_bytes / 1024, 1),
        "assets_count": assets_count,
        "res_kb": round(res_bytes / 1024, 1),
        "lib_kb": round(lib_bytes / 1024, 1),
        "entry_count": entry_count,
    }


def load_json(path: str | None) -> dict | None:
    if not path:
        return None
    p = Path(path)
    if not p.exists():
        return None
    try:
        return json.loads(p.read_text(encoding="utf-8"))
    except Exception:
        return None


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--native-apk", required=True)
    parser.add_argument("--hybrid-apk", required=True)
    parser.add_argument("--webview-apk", required=True)
    parser.add_argument("--native-meta")
    parser.add_argument("--hybrid-meta")
    parser.add_argument("--webview-meta")
    parser.add_argument("--logic-jvm")
    parser.add_argument("--logic-js")
    parser.add_argument("--emulator-json")
    parser.add_argument("--out-md", default="benchmark-report.md")
    parser.add_argument("--out-json", default="benchmark-report.json")
    args = parser.parse_args()

    variants = [
        ("native", "1. Native Kotlin (Compose)", Path(args.native_apk), load_json(args.native_meta)),
        ("hybrid", "2. Kotlin + WebView (Hybrid)", Path(args.hybrid_apk), load_json(args.hybrid_meta)),
        ("webview", "3. Pure WebView (React Bundle)", Path(args.webview_apk), load_json(args.webview_meta)),
    ]

    report_items = []
    for key, label, apk_path, meta in variants:
        stats = inspect_apk(apk_path)
        stats["key"] = key
        stats["label"] = label
        stats["build_seconds"] = meta.get("build_seconds") if meta else None
        report_items.append(stats)

    logic_jvm = load_json(args.logic_jvm)
    logic_js = load_json(args.logic_js)
    emu = load_json(args.emulator_json)

    lines = [
        "## 📊 So sánh 3 bản build APK & Hiệu năng (GitHub Actions)",
        "",
        "### 1. Kích thước APK, Cấu trúc & Thời gian build (đo thực tế)",
        "",
        "| Phiên bản | Dung lượng APK | Giải nén | DEX (số file) | Web Assets | Resources | File trong ZIP | Thời gian build |",
        "|---|---:|---:|---:|---:|---:|---:|---:|",
    ]

    for item in report_items:
        if not item.get("exists"):
            lines.append(f"| **{item['label']}** | ❌ Thiếu | - | - | - | - | - | - |")
            continue
        bsec = f"{item['build_seconds']:.1f}s" if isinstance(item.get("build_seconds"), (int, float)) else "N/A"
        lines.append(
            f"| **{item['label']}** | `{item['apk_mb']:.2f} MB` ({item['apk_kb']:.0f} KB) "
            f"| `{item['uncompressed_mb']:.2f} MB` "
            f"| `{item['dex_kb']:.0f} KB` ({item['dex_count']}) "
            f"| `{item['assets_kb']:.1f} KB` ({item['assets_count']}) "
            f"| `{item['res_kb']:.0f} KB` "
            f"| `{item['entry_count']}` "
            f"| `{bsec}` |"
        )

    lines.extend([
        "",
        "### 2. Benchmark thuật toán cục bộ (`PredictionEngine` + `RoadLogic`, đo thực tế trên cùng runner)",
        "",
    ])

    if logic_jvm or logic_js:
        lines.extend([
            "| Engine | Số vòng lặp | Độ dài chuỗi | Tổng thời gian | Trung bình / lượt | Thông lượng |",
            "|---|---:|---:|---:|---:|---:|",
        ])
        for name, data in [("Kotlin / JVM (Native)", logic_jvm), ("JavaScript / V8 (WebView)", logic_js)]:
            if not data:
                continue
            lines.append(
                f"| **{name}** | `{data['iterations']:,}` | `{data['sequence_length']}` "
                f"| `{data['elapsed_ms']:.1f} ms` | `{data['us_per_op']:.2f} µs` | `{data['ops_per_sec']:,.0f} ops/s` |"
            )
        if logic_jvm and logic_js and logic_jvm.get("elapsed_ms", 0) > 0:
            ratio = logic_js["elapsed_ms"] / logic_jvm["elapsed_ms"]
            if ratio >= 1.0:
                lines.append(f"\n> ⚡ **Kết luận logic:** Kotlin/JVM nhanh hơn JS/V8 khoảng **`{ratio:.2f}×`** trên cùng dữ liệu test.")
            else:
                lines.append(f"\n> ⚡ **Kết luận logic:** JS/V8 nhanh hơn Kotlin/JVM khoảng **`{(1/ratio):.2f}×`** trên cùng dữ liệu test.")
    else:
        lines.append("_Chưa có dữ liệu micro-benchmark engine._")

    lines.extend([
        "",
        "### 3. Benchmark runtime trên Android Emulator (Cold Start · RAM PSS · Frame Jank)",
        "",
    ])

    if emu and emu.get("results"):
        lines.extend([
            "| Phiên bản | Package | Cold Start (TotalTime) | RAM (TOTAL PSS) | Tổng frame | Frame lag (Jank) |",
            "|---|---|---:|---:|---:|---:|",
        ])
        for r in emu["results"]:
            if not r.get("ok"):
                lines.append(f"| **{r['label']}** | `{r['package']}` | ❌ Lỗi | - | - | - |")
                continue
            lines.append(
                f"| **{r['label']}** | `{r['package']}` "
                f"| `{r['cold_start_ms']} ms` "
                f"| `{r['pss_mb']:.1f} MB` "
                f"| `{r['total_frames']}` "
                f"| `{r['janky_frames']} ({r['jank_pct']:.1f}%)` |"
            )
    else:
        reason = emu.get("skipped_reason") if emu else "Không bật hoặc runner không hỗ trợ KVM."
        lines.append(f"_Bỏ qua emulator benchmark: {reason}_")

    lines.extend([
        "",
        "### 4. Đặc điểm kiến trúc & Gợi ý chọn bản",
        "",
        "- **1. Native Kotlin (Compose):** Không dùng WebView, không tốn RAM Chromium engine, hỗ trợ đổi 4 icon APK thật qua `activity-alias`, rendering trực tiếp bằng Jetpack Compose / Skia.",
        "- **2. Kotlin + WebView (Hybrid):** Thanh trên và cụm nút nhanh native có rung haptic gọi qua `@JavascriptInterface` (`TestLogicBridge`) sang `PredictionEngine` Kotlin; phần bảng cầu hiển thị bằng React WebView.",
        "- **3. Pure WebView:** Nhẹ về code Android nhất (không kéo Compose / AndroidX), dùng toàn bộ bundle React HTML/JS/CSS trong `assets/www/`, nhưng khi chạy trên điện thoại vẫn cần tiến trình Android WebView / Chromium.",
        "",
    ])

    md = "\n".join(lines)
    Path(args.out_md).write_text(md, encoding="utf-8")
    Path(args.out_json).write_text(
        json.dumps(
            {
                "apks": report_items,
                "logic_jvm": logic_jvm,
                "logic_js": logic_js,
                "emulator": emu,
            },
            indent=2,
            ensure_ascii=False,
        ),
        encoding="utf-8",
    )
    print(md)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Generate crisp Android launcher icons (default + 4 switchable styles) for TestLogic."""

from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SRC_ICON = ROOT / "public" / "app-icon.jpg"
NATIVE_RES_DIR = ROOT / "android-native" / "app" / "src" / "main" / "res"
FALLBACK_RES_DIR = ROOT / "android" / "app" / "src" / "main" / "res"
RES_DIR = NATIVE_RES_DIR if NATIVE_RES_DIR.exists() else FALLBACK_RES_DIR

DENSITIES = {
    "mipmap-mdpi": (48, 108),
    "mipmap-hdpi": (72, 162),
    "mipmap-xhdpi": (96, 216),
    "mipmap-xxhdpi": (144, 324),
    "mipmap-xxxhdpi": (192, 432),
}

ICON_VARIANTS = {
    "obsidian": {"bg": "#0b0e14", "ring": "#10b981", "dot": "#f43f5e", "accent": "#f59e0b"},
    "emerald": {"bg": "#062018", "ring": "#34d399", "dot": "#fbbf24", "accent": "#10b981"},
    "crimson": {"bg": "#230b12", "ring": "#fb7185", "dot": "#38bdf8", "accent": "#f43f5e"},
    "mono": {"bg": "#16181d", "ring": "#f1f5f9", "dot": "#94a3b8", "accent": "#cbd5e1"},
}


RESAMPLE_LANCZOS = getattr(Image, "Resampling", Image).LANCZOS


def make_square_icon(img: Image.Image, size: int) -> Image.Image:
    return img.resize((size, size), RESAMPLE_LANCZOS)


def make_round_icon(img: Image.Image, size: int) -> Image.Image:
    base = make_square_icon(img, size).convert("RGBA")
    mask = Image.new("L", (size, size), 0)
    draw = ImageDraw.Draw(mask)
    draw.ellipse((0, 0, size - 1, size - 1), fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(base, (0, 0), mask)
    return out


def make_adaptive_foreground(img: Image.Image, size: int) -> Image.Image:
    # Adaptive icons display the center ~66% inside launcher masks; scale artwork to 88%
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    inner = int(round(size * 0.88))
    resized = img.resize((inner, inner), RESAMPLE_LANCZOS).convert("RGBA")
    offset = (size - inner) // 2
    canvas.paste(resized, (offset, offset), resized)
    return canvas


def draw_emblem_artwork(bg_hex: str, ring_hex: str, dot_hex: str, accent_hex: str, size: int = 512) -> Image.Image:
    """Render a crisp 2x supersampled emblem matching AppIconMark.tsx."""
    s = size * 2
    img = Image.new("RGBA", (s, s), bg_hex)
    draw = ImageDraw.Draw(img)

    # Scale from 64x64 viewBox in AppIconMark.tsx
    k = s / 64.0

    # Left ring: cx=25, cy=32, r=11.5, strokeWidth=6.5
    lx, ly, lr = 25 * k, 32 * k, 11.5 * k
    lw = max(2, int(round(6.5 * k)))
    draw.ellipse((lx - lr, ly - lr, lx + lr, ly + lr), outline=ring_hex, width=lw)

    # Right sphere + accent border: cx=41, cy=32, outer r=12 (stroke 4), inner fill r=8.5
    rx, ry = 41 * k, 32 * k
    r_outer = 12 * k
    r_inner = 8.5 * k
    aw = max(2, int(round(4.0 * k)))
    draw.ellipse((rx - r_outer, ry - r_outer, rx + r_outer, ry + r_outer), outline=accent_hex, width=aw)
    draw.ellipse((rx - r_inner, ry - r_inner, rx + r_inner, ry + r_inner), fill=dot_hex)

    return img.resize((size, size), RESAMPLE_LANCZOS)


def write_adaptive_xml(anydpi_dir: Path, name: str, bg_color_name: str, fg_mipmap_name: str) -> None:
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@color/{bg_color_name}" />\n'
        f'    <foreground android:drawable="@mipmap/{fg_mipmap_name}" />\n'
        '</adaptive-icon>\n'
    )
    (anydpi_dir / f"{name}.xml").write_text(xml, encoding="utf-8")
    (anydpi_dir / f"{name}_round.xml").write_text(xml, encoding="utf-8")


import argparse


def generate_for_res_dir(res_dir: Path, include_aliases: bool = True) -> None:
    if not SRC_ICON.exists():
        raise FileNotFoundError(f"Source icon not found: {SRC_ICON}")
    res_dir.mkdir(parents=True, exist_ok=True)

    obsidian_img = Image.open(SRC_ICON).convert("RGBA")
    artworks: dict[str, Image.Image] = {"obsidian": obsidian_img}
    if include_aliases:
        for variant, colors in ICON_VARIANTS.items():
            if variant != "obsidian":
                artworks[variant] = draw_emblem_artwork(
                    colors["bg"], colors["ring"], colors["dot"], colors["accent"], size=512
                )

    for folder, (legacy_px, fg_px) in DENSITIES.items():
        out_dir = res_dir / folder
        out_dir.mkdir(parents=True, exist_ok=True)

        # Default ic_launcher (obsidian)
        make_square_icon(obsidian_img, legacy_px).save(out_dir / "ic_launcher.png", "PNG")
        make_round_icon(obsidian_img, legacy_px).save(out_dir / "ic_launcher_round.png", "PNG")
        make_adaptive_foreground(obsidian_img, fg_px).save(out_dir / "ic_launcher_foreground.png", "PNG")

        if include_aliases:
            for variant, art in artworks.items():
                make_square_icon(art, legacy_px).save(out_dir / f"ic_launcher_{variant}.png", "PNG")
                make_round_icon(art, legacy_px).save(out_dir / f"ic_launcher_{variant}_round.png", "PNG")
                make_adaptive_foreground(art, fg_px).save(out_dir / f"ic_launcher_{variant}_foreground.png", "PNG")

    values_dir = res_dir / "values"
    values_dir.mkdir(parents=True, exist_ok=True)
    color_lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        f'    <color name="ic_launcher_background">{ICON_VARIANTS["obsidian"]["bg"]}</color>',
    ]
    if include_aliases:
        for variant, colors in ICON_VARIANTS.items():
            color_lines.append(f'    <color name="ic_launcher_bg_{variant}">{colors["bg"]}</color>')
    color_lines.append("</resources>\n")
    (values_dir / "ic_launcher_background.xml").write_text("\n".join(color_lines), encoding="utf-8")

    anydpi_dir = res_dir / "mipmap-anydpi-v26"
    anydpi_dir.mkdir(parents=True, exist_ok=True)
    write_adaptive_xml(anydpi_dir, "ic_launcher", "ic_launcher_background", "ic_launcher_foreground")
    if include_aliases:
        for variant in ICON_VARIANTS:
            write_adaptive_xml(
                anydpi_dir,
                f"ic_launcher_{variant}",
                f"ic_launcher_bg_{variant}",
                f"ic_launcher_{variant}_foreground",
            )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument(
        "--res-dir",
        type=str,
        default=str(RES_DIR),
        help="Target Android res directory",
    )
    parser.add_argument(
        "--base-only",
        action="store_true",
        help="Generate only base ic_launcher icons (no activity-alias variants)",
    )
    args = parser.parse_args()
    generate_for_res_dir(Path(args.res_dir), include_aliases=not args.base_only)
    mode = "base" if args.base_only else "default + 4 switchable"
    print(f"Generated {mode} Android launcher icon set in {args.res_dir} successfully.")


if __name__ == "__main__":
    main()


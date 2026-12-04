import os
from pathlib import Path

OUT_DIR = Path("app/src/main/assets/models/lut_pack_cinema")
OUT_DIR.mkdir(parents=True, exist_ok=True)

LUTS = {
    "01_pixel_vivid": (1.12, 1.12, 1.16, 0.01, 0.01, 0.02),
    "02_cinematic_teal_orange": (1.18, 1.02, 0.92, 0.03, 0.00, 0.04),
    "03_kodak_portra_400": (1.08, 1.03, 0.94, 0.03, 0.02, 0.01),
    "04_fuji_velvia": (1.15, 1.20, 1.14, -0.02, 0.00, -0.01),
    "05_noir_bw": (0.34, 0.66, 0.12, -0.04, -0.04, -0.04),
    "06_cyberpunk_neon": (1.20, 0.92, 1.28, -0.01, 0.00, 0.04),
    "07_golden_hour": (1.18, 1.05, 0.82, 0.04, 0.02, -0.02),
    "08_moody_matte": (0.88, 0.90, 0.94, 0.06, 0.06, 0.08),
    "09_plog_flat": (0.76, 0.76, 0.76, 0.12, 0.12, 0.12),
    "10_ultra_hdr_boost": (1.22, 1.22, 1.22, -0.03, -0.03, -0.03),
    "11_vintage_1970s": (1.06, 0.98, 0.80, 0.04, 0.03, 0.05),
    "12_emerald_forest": (0.88, 1.16, 1.02, -0.01, 0.02, 0.01),
    "13_desert_warmth": (1.16, 1.02, 0.84, 0.04, 0.01, -0.02),
    "14_arctic_blue": (0.86, 1.02, 1.22, -0.02, 0.01, 0.05),
    "15_dramatic_mono": (0.42, 0.72, 0.14, -0.08, -0.08, -0.08),
    "16_pastel_dream": (1.02, 1.00, 1.06, 0.08, 0.07, 0.09),
    "17_tokyo_night": (1.06, 0.96, 1.24, -0.03, -0.01, 0.04),
    "18_infrared_art": (1.12, 0.82, 0.90, 0.00, -0.03, 0.00),
    "19_sepia_archive": (1.08, 0.96, 0.78, 0.03, 0.02, 0.00),
    "20_plog_to_rec709": (1.28, 1.28, 1.28, -0.14, -0.14, -0.14),
}

SIZE = 33
for name, (sr, sg, sb, br, bg, bb) in LUTS.items():
    is_mono = name in ("05_noir_bw", "15_dramatic_mono")
    lines = [
        f'TITLE "{name}"',
        f"LUT_3D_SIZE {SIZE}",
        "DOMAIN_MIN 0.0 0.0 0.0",
        "DOMAIN_MAX 1.0 1.0 1.0",
    ]
    for b_i in range(SIZE):
        b = b_i / (SIZE - 1)
        for g_i in range(SIZE):
            g = g_i / (SIZE - 1)
            for r_i in range(SIZE):
                r = r_i / (SIZE - 1)
                if is_mono:
                    luma = max(0.0, min(1.0, r * sr + g * sg + b * sb + br))
                    lines.append(f"{luma:.5f} {luma:.5f} {luma:.5f}")
                else:
                    nr = max(0.0, min(1.0, r * sr + br))
                    ng = max(0.0, min(1.0, g * sg + bg))
                    nb = max(0.0, min(1.0, b * sb + bb))
                    lines.append(f"{nr:.5f} {ng:.5f} {nb:.5f}")
    (OUT_DIR / f"{name}.cube").write_text("\n".join(lines) + "\n", encoding="utf-8")

print(f"Generated {len(LUTS)} 33x33x33 3D .cube LUTs in {OUT_DIR}")

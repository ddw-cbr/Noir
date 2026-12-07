"""
Noir line icons: original artwork, one consistent style (24x24 grid, 1.5 stroke, round caps).
Writes app/src/main/res/drawable/noir_icon_<name>.xml and a preview sheet (SVG) to the path given.
Usage: python3 tools/icons/generate_icons.py [preview.svg]
"""
import os
import re
import sys

STROKE = 1.5
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app/src/main/res/drawable")


def C(cx, cy, r):
    return f"M{cx - r},{cy} A{r},{r} 0 1,0 {cx + r},{cy} A{r},{r} 0 1,0 {cx - r},{cy} Z"


def R(x, y, w, h, r):
    return (f"M{x + r},{y} H{x + w - r} A{r},{r} 0 0 1 {x + w},{y + r} V{y + h - r} "
            f"A{r},{r} 0 0 1 {x + w - r},{y + h} H{x + r} A{r},{r} 0 0 1 {x},{y + h - r} "
            f"V{y + r} A{r},{r} 0 0 1 {x + r},{y} Z")


def dots(*points, r=0.9):
    return [C(x, y, r) for x, y in points]


# name -> (stroked paths, filled paths)
ICONS = {
    "phone": (["M6.6,3.5 H9 L10.5,7.6 L8.5,9 A11,11 0 0,0 15,15.5 L16.4,13.5 L20.5,15 V17.4 "
               "A2.2,2.2 0 0,1 18.3,19.6 A15.6,15.6 0 0,1 4.4,5.7 A2.2,2.2 0 0,1 6.6,3.5 Z"], []),
    "message": (["M6,3.5 H18 A2,2 0 0 1 20,5.5 V14.5 A2,2 0 0 1 18,16.5 H10 L6,20 V16.5 "
                 "A2,2 0 0 1 4,14.5 V5.5 A2,2 0 0 1 6,3.5 Z", "M8,8.5 H16 M8,12 H13"], []),
    "chat": (["M12,4 A8,7.5 0 1,1 6.34,16.8 L4.5,20 L4.75,14.67 A8,7.5 0 0,1 12,4 Z"], []),
    "chats": (["M5.5,4.5 H15 A2,2 0 0 1 17,6.5 V11 A2,2 0 0 1 15,13 H9 L6,15.5 V13 H5.5 "
               "A2,2 0 0 1 3.5,11 V6.5 A2,2 0 0 1 5.5,4.5 Z",
               "M17,9 H18.5 A2,2 0 0 1 20.5,11 V15.5 A2,2 0 0 1 18.5,17.5 V20 L15.5,17.5 H11 "
               "A2,2 0 0 1 9,15.5 V13"], []),
    "mail": ([R(3, 5.5, 18, 13, 2), "M3.6,7.2 L12,13 L20.4,7.2"], []),
    "camera": (["M4,8 A2,2 0 0 1 6,6 H8 L9.5,4 H14.5 L16,6 H18 A2,2 0 0 1 20,8 V17 "
                "A2,2 0 0 1 18,19 H6 A2,2 0 0 1 4,17 Z", C(12, 12.5, 3.5)], []),
    "video_camera": ([R(3, 7, 12, 10, 2), "M15,10.5 L21,7.5 V16.5 L15,13.5"], []),
    "picture": ([R(3.5, 4.5, 17, 15, 2), "M3.5,16 L9,11 L13.5,15 L16,12.5 L20.5,16.5", C(15.5, 8.5, 1.5)], []),
    "globe": ([C(12, 12, 8.5), "M3.5,12 H20.5", "M12,3.5 A4.2,8.5 0 0 1 12,20.5 A4.2,8.5 0 0 1 12,3.5 Z"], []),
    "compass": ([C(12, 12, 8.5), "M15,9 L13.2,13.2 L9,15 L10.8,10.8 Z"], []),
    "maps": (["M12,21 C12,21 5,14.5 5,9.5 A7,7 0 0,1 19,9.5 C19,14.5 12,21 12,21 Z", C(12, 9.5, 2.5)], []),
    "navigation": (["M12,3.5 L19,20 L12,16.5 L5,20 Z"], []),
    "car": (["M5.5,16 H3.5 V12.5 A1.5,1.5 0 0 1 5,11 L7.5,7.5 H14.5 L17.5,11 H19 A1.5,1.5 0 0 1 20.5,12.5 V16 H18.5",
             "M14.5,16 H9.5", C(7.5, 16, 2), C(16.5, 16, 2)], []),
    "music": (["M9,17.5 V5.5 L19,3.5 V15.5", C(6.8, 17.5, 2.2), C(16.8, 15.5, 2.2)], []),
    "headphones": (["M4.5,14 V12 A7.5,7.5 0 0 1 19.5,12 V14", R(3.5, 13.5, 4, 6.5, 1.5), R(16.5, 13.5, 4, 6.5, 1.5)], []),
    "bars": (["M6,20 V12 M10,20 V5 M14,20 V9 M18,20 V14"], []),
    "wave": (["M4,12 V12 M7.5,9 V15 M11,5.5 V18.5 M14.5,8 V16 M18,10 V14 M21,12 V12"], []),
    "mic": ([R(9, 3.5, 6, 11, 3), "M5.5,11 A6.5,6.5 0 0 0 18.5,11", "M12,17.5 V20.5 M9,20.5 H15"], []),
    "podcast": ([C(12, 11, 2), "M8.3,14.7 A5.2,5.2 0 1 1 15.7,14.7", "M5.8,17.2 A8.8,8.8 0 1 1 18.2,17.2", "M12,13 V20.5"], []),
    "video": ([R(3, 5, 18, 14, 3), "M10,9 L15,12 L10,15 Z"], []),
    "video_vertical": ([R(6.5, 3, 11, 18, 2.5), "M10.5,9.5 L14.5,12 L10.5,14.5 Z"], []),
    "tv": ([R(3, 4.5, 18, 12.5, 2), "M8,20.5 H16 M12,17 V20.5"], []),
    "calendar": ([R(3.5, 5, 17, 15, 2), "M3.5,9.5 H20.5 M8,3 V6.5 M16,3 V6.5"], dots((8.5, 14), (12, 14), (15.5, 14))),
    "clock": ([C(12, 12, 8.5), "M12,7 V12 L15.5,14"], []),
    "alarm": ([C(12, 13, 7), "M12,9.5 V13 L14.5,14.5", "M4,6.5 L7,4 M20,6.5 L17,4"], []),
    "calculator": ([R(5, 3, 14, 18, 2.5), R(8, 6, 8, 3.5, 0.8)],
                   dots((9, 13.5), (12, 13.5), (15, 13.5), (9, 17), (12, 17), (15, 17))),
    "notes": ([R(5, 3.5, 14, 17, 2), "M8.5,8.5 H15.5 M8.5,12 H15.5 M8.5,15.5 H12.5"], []),
    "document": (["M13.5,3.5 H6.5 A1.5,1.5 0 0 0 5,5 V19 A1.5,1.5 0 0 0 6.5,20.5 H17.5 "
                  "A1.5,1.5 0 0 0 19,19 V9 Z", "M13.5,3.5 V9 H19", "M8.5,13 H15.5 M8.5,16.5 H13"], []),
    "table": ([R(4, 4, 16, 16, 2), "M4,9.5 H20 M4,14.5 H20 M10,9.5 V20"], []),
    "tasks": (["M4.5,7 L6,8.5 L8.5,6", "M11.5,7.2 H19.5", "M4.5,12.5 L6,14 L8.5,11.5", "M11.5,12.7 H19.5",
               "M11.5,18.2 H19.5", C(6.5, 18, 1.3)], []),
    "folder": (["M3.5,7 A1.5,1.5 0 0 1 5,5.5 H9.5 L11.5,7.5 H19 A1.5,1.5 0 0 1 20.5,9 V17.5 "
                "A1.5,1.5 0 0 1 19,19 H5 A1.5,1.5 0 0 1 3.5,17.5 Z"], []),
    "cloud": (["M7,18.5 A4,4 0 0 1 6.5,10.5 A5.5,5.5 0 0 1 17,9.5 A4.5,4.5 0 0 1 17.5,18.5 Z"], []),
    "download": (["M12,4 V15 M7.5,10.5 L12,15 L16.5,10.5 M5,19.5 H19"], []),
    "bag": (["M5.5,8 H18.5 L17.5,20 H6.5 Z", "M9,10 V7 A3,3 0 0 1 15,7 V10"], []),
    "cart": (["M3,4.5 H5.5 L8,15.5 H18 L20,8 H6.5"], [] + dots((9, 19), (17, 19), r=1.2)),
    "bank": (["M3.5,9 L12,4 L20.5,9 Z", "M5.5,11.5 V17 M9.8,11.5 V17 M14.2,11.5 V17 M18.5,11.5 V17", "M3.5,19.5 H20.5"], []),
    "card": ([R(3, 5.5, 18, 13, 2), "M3,10 H21", "M6.5,15 H10"], []),
    "wallet": ([R(3.5, 6.5, 17, 13, 2), "M20.5,11 H16 A1.75,1.75 0 0 0 16,14.5 H20.5", "M6,6.5 L15,3.5 L16,6.5"], []),
    "sun": ([C(12, 12, 4), "M12,3 V4.5 M12,19.5 V21 M3,12 H4.5 M19.5,12 H21 M5.6,5.6 L6.7,6.7 "
             "M17.3,17.3 L18.4,18.4 M5.6,18.4 L6.7,17.3 M17.3,6.7 L18.4,5.6"], []),
    "heart": (["M12,20 C12,20 3.5,14.5 3.5,9 A4.25,4.25 0 0 1 12,7 A4.25,4.25 0 0 1 20.5,9 C20.5,14.5 12,20 12,20 Z"], []),
    "dumbbell": (["M6.5,7.5 V16.5 M17.5,7.5 V16.5 M3.5,10 V14 M20.5,10 V14 M6.5,12 H17.5"], []),
    "book": (["M12,6.5 C10,5 7,4.5 4,5 V18 C7,17.5 10,18 12,19.5 C14,18 17,17.5 20,18 V5 C17,4.5 14,5 12,6.5 Z",
              "M12,6.5 V19.5"], []),
    "news": ([R(3.5, 4.5, 17, 15, 2), R(6.5, 7.5, 5, 4, 0.5), "M14,8 H17.5 M14,11 H17.5 M6.5,14.5 H17.5 M6.5,17 H14"], []),
    "person": ([C(12, 8.5, 3.8), "M4.5,20 A7.5,7 0 0 1 19.5,20"], []),
    "people": ([C(9, 8.5, 3.2), "M3,19.5 A6,6 0 0 1 15,19.5", "M15,5.6 A3,3 0 0 1 15,11.4", "M17,14 A6,6 0 0 1 21,19.5"], []),
    "briefcase": ([R(3.5, 7.5, 17, 12, 2), "M8.5,7.5 V5.5 A1.5,1.5 0 0 1 10,4 H14 A1.5,1.5 0 0 1 15.5,5.5 V7.5",
                   "M3.5,12.5 H20.5"], []),
    "at": ([C(12, 12, 3.2), "M15.2,9 V13.5 A2.5,2.5 0 0 0 20.2,13.5 V12 A8.2,8.2 0 1 0 16.5,18.9"], []),
    "gamepad": (["M7,7.5 H17 A4.5,4.5 0 0 1 21.2,13.6 L20.3,16.5 A2.3,2.3 0 0 1 16.5,17.4 L14.8,15.5 H9.2 "
                 "L7.5,17.4 A2.3,2.3 0 0 1 3.7,16.5 L2.8,13.6 A4.5,4.5 0 0 1 7,7.5 Z", "M7.5,10 V13 M6,11.5 H9"],
                dots((15.5, 10.5), (17.5, 12.5))),
    "sparkle": (["M12,3.5 C12.6,8.5 15.5,11.4 20.5,12 C15.5,12.6 12.6,15.5 12,20.5 "
                 "C11.4,15.5 8.5,12.6 3.5,12 C8.5,11.4 11.4,8.5 12,3.5 Z"], []),
    "terminal": ([R(3, 4.5, 18, 15, 2), "M7,9.5 L10,12 L7,14.5 M12.5,15 H17"], []),
    "key": ([C(7.5, 12, 3.5), "M11,12 H20.5 V15 M17.5,12 V14.5"], []),
    "shield": (["M12,3.5 L19.5,6.5 V11.5 C19.5,16 16.2,19.2 12,20.5 C7.8,19.2 4.5,16 4.5,11.5 V6.5 Z"], []),
    "lock": ([R(5, 10.5, 14, 10, 2), "M8,10.5 V7.5 A4,4 0 0 1 16,7.5 V10.5"], []),
    "scan": (["M4,8.5 V5.5 A1.5,1.5 0 0 1 5.5,4 H8.5 M15.5,4 H18.5 A1.5,1.5 0 0 1 20,5.5 V8.5 "
              "M20,15.5 V18.5 A1.5,1.5 0 0 1 18.5,20 H15.5 M8.5,20 H5.5 A1.5,1.5 0 0 1 4,18.5 V15.5", "M4,12 H20"], []),
    "home": (["M4,10.5 L12,4 L20,10.5", "M6,9 V19.5 H18 V9", "M10,19.5 V14.5 H14 V19.5"], []),
    "food": (["M7,3.5 V20.5", "M4.5,3.5 V8 A2.5,2.5 0 0 0 9.5,8 V3.5", "M17,20.5 V3.5 C14.5,4.5 14,8 14,12.5 H17"], []),
    "search": ([C(10.5, 10.5, 6.5), "M15.3,15.3 L20.5,20.5"], []),
    "pencil": (["M4,20 L5,15.5 L15.5,5 A2.47,2.47 0 0 1 19,8.5 L8.5,19 Z", "M13.5,7 L17,10.5"], []),
    "ticks": (["M3,12.5 L7,16.5 L15,8 M11,15 L12.5,16.5 L20.5,8"], []),
    "plane": (["M20.5,4 L3.5,11 L10,13.5 L12.5,20 Z", "M10,13.5 L20.5,4"], []),
    "grid": ([R(4, 4, 6.5, 6.5, 1.5), R(13.5, 4, 6.5, 6.5, 1.5), R(4, 13.5, 6.5, 6.5, 1.5), R(13.5, 13.5, 6.5, 6.5, 1.5)], []),
    "sliders": (["M4,7 H12 M16,7 H20 M4,17 H7 M11,17 H20", C(14, 7, 2), C(9, 17, 2)], []),
    "translate": (["M4,6 H13 M8.5,4 V6 M11,6 C10.5,10 8,13 4.5,14.5 M6.5,9.5 C7.5,11.5 9.5,13 12,14",
                   "M13,20 L16.5,11 L20,20 M14.2,17 H18.8"], []),
    "add": ([C(12, 12, 8.5), "M12,8 V16 M8,12 H16"], []),
}


def vector_xml(stroked, filled):
    paths = []
    for d in stroked:
        paths.append(f'''    <path
        android:pathData="{d}"
        android:strokeWidth="{STROKE}"
        android:strokeColor="#FFFFFFFF"
        android:strokeLineCap="round"
        android:strokeLineJoin="round" />''')
    for d in filled:
        paths.append(f'''    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{d}" />''')
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- Noir line icon (original artwork), generated by tools/icons/generate_icons.py -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="24dp"\n    android:height="24dp"\n'
            '    android:viewportWidth="24"\n    android:viewportHeight="24">\n'
            + "\n".join(paths) + "\n</vector>\n")


THIN_STROKE = 0.6


def thin_svg(stroked, filled):
    """Same icon with a thin line, to sit next to the built-in Arcticons (1 unit on a 48 grid)"""
    parts = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">']
    for d in stroked:
        parts.append(f'<path d="{d}" fill="none" stroke="#fff" stroke-width="{THIN_STROKE}" '
                     f'stroke-linecap="round" stroke-linejoin="round"/>')
    for d in filled:
        parts.append(f'<path d="{d}" fill="#fff"/>')
    parts.append('</svg>')
    return "".join(parts)


def preview_svg(path):
    cols, cell = 8, 96
    names = sorted(ICONS)
    rows = (len(names) + cols - 1) // cols
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{cols * cell}" height="{rows * cell}">',
             f'<rect width="100%" height="100%" fill="#000"/>']
    for i, name in enumerate(names):
        x, y = (i % cols) * cell, (i // cols) * cell
        stroked, filled = ICONS[name]
        parts.append(f'<g transform="translate({x + 24},{y + 8}) scale(2)">')
        for d in stroked:
            parts.append(f'<path d="{d}" fill="none" stroke="#fff" stroke-width="{STROKE}" '
                         f'stroke-linecap="round" stroke-linejoin="round"/>')
        for d in filled:
            parts.append(f'<path d="{d}" fill="#fff"/>')
        parts.append('</g>')
        parts.append(f'<text x="{x + cell / 2}" y="{y + 84}" fill="#888" font-size="10" '
                     f'font-family="sans-serif" text-anchor="middle">{name}</text>')
    parts.append('</svg>')
    with open(path, "w") as f:
        f.write("\n".join(parts))


if __name__ == "__main__":
    for name, (stroked, filled) in ICONS.items():
        with open(os.path.join(OUT, f"noir_icon_{name}.xml"), "w") as f:
            f.write(vector_xml(stroked, filled))
    thin_dir = os.path.join(ROOT, "app/src/main/assets/noir_thin")
    os.makedirs(thin_dir, exist_ok=True)
    for name, (stroked, filled) in ICONS.items():
        # Dots shrink with the line so they keep the same weight
        small = []
        for d in filled:
            m = re.match(r"M([\d.-]+),([\d.-]+) A([\d.]+),", d)
            if m:
                r = float(m.group(3))
                small.append(C(round(float(m.group(1)) + r, 3), float(m.group(2)), round(r * 0.6, 3)))
            else:
                small.append(d)
        with open(os.path.join(thin_dir, f"{name}.svg"), "w") as f:
            f.write(thin_svg(stroked, small))
    kotlin = os.path.join(ROOT, "app/src/main/java/app/olauncher/helper/NoirIcons.kt")
    with open(kotlin, "w") as f:
        f.write("package app.olauncher.helper\n\nimport app.olauncher.R\n\n"
                "/** Generated by tools/icons/generate_icons.py: every Noir line icon by name */\n"
                "object NoirIcons {\n    val ALL: Map<String, Int> = linkedMapOf(\n")
        for name in sorted(ICONS):
            if name != "add":
                f.write(f'        "{name}" to R.drawable.noir_icon_{name},\n')
        f.write("    )\n}\n")
    if len(sys.argv) > 1:
        preview_svg(sys.argv[1])
    print(len(ICONS), "icons")

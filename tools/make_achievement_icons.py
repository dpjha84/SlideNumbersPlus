"""Draws the 13 achievement icons (512x512) for Play Games Services."""
import math, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter

FONT = "app/src/main/res/font/lilita_one.ttf"
OUT = sys.argv[1] if len(sys.argv) > 1 else "docs/store/achievements"
# file name, big text, small text, ring colour
ICONS = [
    ("01_first_arrival", "1", "WIN", (255, 196, 61)),
    ("02_frequent_flyer", "10", "WINS", (255, 196, 61)),
    ("03_globetrotter", "50", "WINS", (255, 150, 40)),
    ("04_perfect_landing", "3", "STARS", (255, 214, 90)),
    ("05_star_cartographer", "25", "x 3 STARS", (255, 214, 90)),
    ("06_local_knowledge", "5", "NO BOOSTERS", (67, 230, 210)),
    ("07_london", "LON", "CLEAR", (108, 198, 255)),
    ("08_paris", "PAR", "CLEAR", (255, 154, 208)),
    ("09_new_york", "NYC", "CLEAR", (255, 120, 90)),
    ("10_world_tourer", "TOUR", "COMPLETE", (160, 120, 255)),
    ("11_three_in_a_row", "3", "DAY STREAK", (67, 230, 160)),
    ("12_week_away", "7", "DAY STREAK", (67, 230, 160)),
    ("13_resident", "30", "DAY STREAK", (255, 196, 61)),
]

def star(d, cx, cy, r, fill):
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else r * 0.42
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    d.polygon(pts, fill=fill)

def make(name, big, small, ring):
    S = 512
    img = Image.new("RGB", (S, S))
    px = img.load()
    for y in range(S):  # night-sky gradient like the game
        t = y / S
        c = (int(58 + 70 * t), int(30 + 25 * t), int(110 + 40 * t))
        for x in range(S):
            px[x, y] = c
    d = ImageDraw.Draw(img)
    d.ellipse((46, 46, 466, 466), fill=(22, 12, 58))
    d.ellipse((46, 46, 466, 466), outline=ring, width=22)
    d.ellipse((84, 84, 428, 428), outline=(255, 255, 255), width=3)
    fb = ImageFont.truetype(FONT, 190 if len(big) <= 2 else 140)
    fs = ImageFont.truetype(FONT, 46 if len(small) < 9 else 38)
    d.text((256, 236), big, font=fb, fill=(255, 244, 220), anchor="mm", stroke_width=8, stroke_fill=(58, 24, 110))
    d.text((256, 360), small, font=fs, fill=ring, anchor="mm")
    if name.startswith(("04", "05")):
        for dx in (-70, 0, 70):
            star(d, 256 + dx, 132, 30 if dx == 0 else 24, ring)
    img.save(f"{OUT}/{name}.png")

for row in ICONS:
    make(*row)

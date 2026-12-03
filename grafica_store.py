"""Grafica per la scheda del Play Store: icona 512x512 e immagine in evidenza 1024x500."""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, r"C:\Users\Lorenzo Fiorentini\LCOpticsStudio")
from lcoptics import cell as C                 # noqa: E402
from lcoptics import droplet as D              # noqa: E402
from lcoptics.materials import PRESETS         # noqa: E402

QUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(QUI, "play_store")
os.makedirs(OUT, exist_ok=True)
ICONA = r"C:\Users\Lorenzo Fiorentini\LCOpticsStudio\lcoptics\icon.png"
F, FB = r"C:\Windows\Fonts\segoeui.ttf", r"C:\Windows\Fonts\segoeuib.ttf"

# icona 512x512, PNG a 32 bit
Image.open(ICONA).convert("RGBA").resize((512, 512), Image.LANCZOS).save(os.path.join(OUT, "icona_512.png"))

# immagine in evidenza 1024x500, senza trasparenza
W, H = 1024, 500
img = Image.new("RGB", (W, H), (24, 24, 28))
d = ImageDraw.Draw(img)
m = PRESETS["E7"]
strip, _ = C.wedge_image(C.Cell(), PRESETS["5CB"], 25, 0, 6, width=W, height=60)
img.paste(Image.fromarray((np.clip(strip, 0, 1) * 255).astype(np.uint8)), (0, H - 60))
ico = Image.open(ICONA).convert("RGBA").resize((92, 92), Image.LANCZOS)
img.paste(ico, (56, 70), ico)
d.text((164, 72), "LC Optics Pocket", font=ImageFont.truetype(FB, 52), fill="white")
d.text((166, 138), "Liquid crystals under the polarizing microscope", font=ImageFont.truetype(F, 24),
       fill=(190, 190, 205))
d.text((58, 200), "Cells \u00b7 droplets \u00b7 interference colours \u00b7 Jones calculus",
       font=ImageFont.truetype(F, 22), fill=(150, 170, 220))
casi = [D.Droplet("Radial", 10), D.Droplet("Bipolar", 10, axis_azimuth_deg=35),
        D.Droplet("Escaped radial", 10, axis_azimuth_deg=-20)]
lato = 150
for i, g in enumerate(casi):
    r = D.render(g, m, 25, pixels=lato, layers=48, margin=1.08)
    img.paste(Image.fromarray((np.clip(r, 0, 1) * 255).astype(np.uint8)), (58 + i * (lato + 22), 258))
d.text((590, 290), "Physics computed on the phone,", font=ImageFont.truetype(F, 24), fill=(220, 220, 230))
d.text((590, 322), "no photographs: choose material,", font=ImageFont.truetype(F, 24), fill=(220, 220, 230))
d.text((590, 354), "temperature and thickness.", font=ImageFont.truetype(F, 24), fill=(220, 220, 230))
img.save(os.path.join(OUT, "immagine_evidenza_1024x500.png"))
print("grafica pronta")

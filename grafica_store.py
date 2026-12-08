"""Grafica per la scheda del Play Store: icona 512x512 e immagine in evidenza 1024x500.

Le gocce, la scala dei colori e il cuneo sono calcolati con il codice dell'app (test/GraficaStore.java):
    javac -encoding UTF-8 -d build/grafica src/com/cammello98/lcopticspocket/Fisica.java test/GraficaStore.java
    java -cp build/grafica GraficaStore build/grafica
    python grafica_store.py build/grafica
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFont

QUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(QUI, "play_store")
IMG = sys.argv[1] if len(sys.argv) > 1 else os.path.join(QUI, "build", "grafica")
os.makedirs(OUT, exist_ok=True)
ICONA = r"C:\Users\Lorenzo Fiorentini\LCOpticsStudio\lcoptics\icon.png"
F, FB = r"C:\Windows\Fonts\segoeui.ttf", r"C:\Windows\Fonts\segoeuib.ttf"
FONDO = (24, 24, 28)


def font(peso, dim):
    return ImageFont.truetype(FB if peso else F, dim)


def tondo(im, raggio):
    """Angoli arrotondati su fondo scuro."""
    m = Image.new("L", im.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, im.size[0] - 1, im.size[1] - 1), raggio, fill=255)
    out = Image.new("RGB", im.size, FONDO)
    out.paste(im, (0, 0), m)
    return out


# icona 512x512, PNG a 32 bit
Image.open(ICONA).convert("RGBA").resize((512, 512), Image.LANCZOS).save(os.path.join(OUT, "icona_512.png"))

# immagine in evidenza 1024x500, senza trasparenza
W, H = 1024, 500
img = Image.new("RGB", (W, H), FONDO)
d = ImageDraw.Draw(img)

cuneo = Image.open(os.path.join(IMG, "cuneo.ppm")).convert("RGB").resize((W, 52), Image.NEAREST)
img.paste(cuneo, (0, H - 52))

ico = Image.open(ICONA).convert("RGBA").resize((84, 84), Image.LANCZOS)
img.paste(ico, (48, 38), ico)
d.text((150, 36), "LC Optics Pocket", font=font(1, 50), fill="white")
d.text((152, 98), "Liquid crystals, crystals and films under the polarizing microscope",
       font=font(0, 22), fill=(190, 190, 205))
d.text((50, 146), "40+ crystals and minerals  \u00b7  lasers and custom light spectra  \u00b7  Jones calculus",
       font=font(0, 19), fill=(150, 170, 220))

lato, x0, y0, passo = 150, 50, 212, 172
riquadri = [("goccia_incrociati.ppm", "Crossed polarizers"), ("goccia_circolari.ppm", "Circular polarizers"),
            ("goccia_lambda.ppm", "\u03bb plate")]
for i, (nome, testo) in enumerate(riquadri):
    g = Image.open(os.path.join(IMG, nome)).convert("RGB").resize((lato, lato), Image.LANCZOS)
    x = x0 + i * passo
    img.paste(tondo(g, 10), (x, y0))
    d.text((x + lato / 2, y0 + lato + 10), testo, font=font(0, 16), fill=(200, 200, 212), anchor="mt")

# scala di "Dal colore": sei ordini, con il riquadro sul colore scelto
scala = Image.open(os.path.join(IMG, "scala.ppm")).convert("RGB")
x = x0 + 3 * passo
tile = Image.new("RGB", (lato, lato), (34, 34, 40))
alt, gap = 21, 4
for k in range(6):
    riga = scala.crop((0, k, scala.size[0], k + 1)).resize((lato - 16, alt), Image.LANCZOS)
    tile.paste(riga, (8, 6 + k * (alt + gap)))
t = ImageDraw.Draw(tile)
sx = 8 + round((lato - 16) * 0.38)
t.rectangle((sx - 4, 6 + 2 * (alt + gap) - 2, sx + 4, 6 + 2 * (alt + gap) + alt + 1), outline="white", width=2)
img.paste(tondo(tile, 10), (x, y0))
d.text((x + lato / 2, y0 + lato + 10), "Colour \u2192 thickness", font=font(0, 16), fill=(200, 200, 212), anchor="mt")

testo = ["Computed on the phone,", "no photographs:", "material, temperature,", "thickness, light source", "and plates."]
for i, r in enumerate(testo):
    d.text((744, 222 + i * 30), r, font=font(0, 21), fill=(220, 220, 230))

img.save(os.path.join(OUT, "immagine_evidenza_1024x500.png"))
img.save(os.path.join(QUI, "docs", "immagine_evidenza.png"))
print("grafica pronta")

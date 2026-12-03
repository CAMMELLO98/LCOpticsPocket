"""Icona dell'app: la stessa di LC Optics Studio, ridimensionata per le varie densità Android."""
import os

from PIL import Image

QUI = os.path.dirname(os.path.abspath(__file__))
im = Image.open(r"C:\Users\Lorenzo Fiorentini\LCOpticsStudio\lcoptics\icon.png").convert("RGBA")
for nome, lato in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    cart = os.path.join(QUI, "res", f"mipmap-{nome}")
    os.makedirs(cart, exist_ok=True)
    im.resize((lato, lato), Image.LANCZOS).save(os.path.join(cart, "ic_launcher.png"))
print("icona pronta")

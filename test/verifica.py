"""Gli stessi casi di Verifica.java calcolati con LC Optics Studio (Python)."""
import sys

import numpy as np

sys.path.insert(0, r"C:\Users\Lorenzo Fiorentini\LCOpticsStudio")
from lcoptics import cell as C                 # noqa: E402
from lcoptics import droplet as D              # noqa: E402
from lcoptics.materials import PRESETS, Material  # noqa: E402

m5, e7 = PRESETS["5CB"], PRESETS["E7"]


def rgb(v):
    return ",".join(str(int(round(x * 255))) for x in v)


for nome, temp in (("riassunto", 25), ("riassunto33", 33)):
    s = C.summary(C.Cell(), m5, temp)
    print(nome, "%.6f %.6f %.6f %.4f %.6f %.6f %.6f" % (s["n_o"], s["n_e"], s["dn"], s["retardation_nm"], s["order"],
                                                       s["half_wave_um"], s["transmission"]))
print("cuneo", " ".join(rgb(v) for v in C.colors(C.Cell(), m5, 25, np.linspace(0.5, 8, 6))))
tn = C.Cell(rubbing_deg=0, twist_deg=90, field_tilt_deg=30, crossed=False)
print("tn", " ".join(rgb(v) for v in C.colors(tn, e7, 40, np.linspace(2, 10, 5))))
u = Material("Mio", 1.502, 1.781, 104.0, b_o=0.0071, b_e=0.0152, lam_ref_um=0.633, t_ref_c=20.0, beta=0.24)
for tt in (-10, 20, 60, 103):
    n_o, n_e = u.indices(0.48, tt)
    print("mio%d %.8f %.8f" % (tt, n_o, n_e))
print("miocuneo", " ".join(rgb(v) for v in C.colors(C.Cell(), u, 70, np.linspace(0.5, 8, 6))))
for k, conf in enumerate(D.CONFIGURATIONS):
    g = D.Droplet(conf, 9, axis_azimuth_deg=30, stage_rotation_deg=10)
    img = D.render(g, e7, 25, pixels=7, layers=20)
    print("goccia%d" % k, " ".join(rgb(v) for v in img.reshape(-1, 3)))

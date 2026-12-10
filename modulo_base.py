"""Costruisce il modulo base di un Android App Bundle dall'output proto di aapt2 e dal classes.dex.

Struttura richiesta da bundletool:
  manifest/AndroidManifest.xml, resources.pb, res/..., dex/classes.dex
"""
import sys
import zipfile

proto, dex, out = sys.argv[1:4]
asset = sys.argv[4] if len(sys.argv) > 4 else None     # cartella da mettere in assets/
with zipfile.ZipFile(proto) as zin, zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zout:
    for nome in zin.namelist():
        dati = zin.read(nome)
        if nome == "AndroidManifest.xml":
            zout.writestr("manifest/AndroidManifest.xml", dati)
        elif nome == "resources.pb" or nome.startswith("res/"):
            zout.writestr(nome, dati)
        else:
            raise SystemExit(f"voce inattesa nel proto: {nome}")
    zout.write(dex, "dex/classes.dex")
    if asset:
        import os
        for nome in sorted(os.listdir(asset)):
            zout.write(os.path.join(asset, nome), "assets/" + nome)
print("modulo base pronto")

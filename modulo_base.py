"""Costruisce il modulo base di un Android App Bundle dall'output proto di aapt2 e dal classes.dex.

Struttura richiesta da bundletool:
  manifest/AndroidManifest.xml, resources.pb, res/..., dex/classes.dex
"""
import sys
import zipfile

proto, dex, out = sys.argv[1:4]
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
print("modulo base pronto")

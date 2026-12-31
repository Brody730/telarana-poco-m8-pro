"""Oculta o regresa el reloj que HyperOS pone encima del fondo de bloqueo.
Uso: python herramientas/reloj-sistema.py ocultar | regresar | ver
El original queda en reloj-original.json, en la carpeta donde lo corras, la primera vez."""
import json, os, subprocess, sys
ADB = "adb"
RES = "reloj-original.json"
K = "constant_template_editor_info"
sh = lambda c: subprocess.run([ADB, "shell", c], capture_output=True, timeout=20).stdout.decode("utf-8", "replace").strip()
def poner(j):
    v = json.dumps(j, separators=(",", ":"), ensure_ascii=False)
    assert "'" not in v
    sh(f"settings put secure {K} '{v}'")
    assert json.loads(sh(f"settings get secure {K}")) == j, "no quedo igual"
j = json.loads(sh(f"settings get secure {K}")); c = j["lockscreenInfo"]["clockInfo"]
if sys.argv[1] == "ver": print({k: c[k] for k in c if "olor" in k and not isinstance(c[k], dict)}, c.get("templateId"), c.get("style"))
elif sys.argv[1] == "ocultar":
    if not os.path.exists(RES): json.dump(j, open(RES, "w", encoding="utf-8"), ensure_ascii=False)
    for k in ("primaryColor", "secondaryColor", "blendColor", "secondaryBlendColor", "infoAreaColor"): c[k] = 0x00FFFFFF
    c["isAutoPrimaryColor"] = c["isAutoSecondaryColor"] = False
    poner(j); print("oculto")
elif sys.argv[1] == "regresar": poner(json.load(open(RES, encoding="utf-8"))); print("regresado")

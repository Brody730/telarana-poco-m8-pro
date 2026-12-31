# rapido.sh: abre y cierra apps desde los iconos del inicio (pagina 2), con pausas cada vez mas cortas entre cerrar y volver a tocar
m(){ log -p i -t PRUEBA "$*"; }
case "$(dumpsys activity activities 2>/dev/null | grep -m1 topResumedActivity)$(dumpsys window 2>/dev/null | grep -m1 -oE 'mDreamingLockscreen=true')" in *Dreaming*) echo "ALTO: bloqueado"; exit 0;; *globallauncher*) ;; *) echo "ALTO: en uso"; exit 0;; esac
m INICIO $1
for d in 0.6 0.3 0.15 0.05; do for a in "telefono 188 2506" "chrome 790 2506" "maps 816 1000" "youtube 1064 1000"; do set -- $a
m "toca $1 pausa=$d"; input tap $2 $3; sleep 0.75; m cierra; input swipe 640 2768 640 1600 80; m soltado; sleep $d; done; done; sleep 1.5; m FIN

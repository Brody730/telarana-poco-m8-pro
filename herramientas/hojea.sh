# hojea.sh VECES : cambia de pagina rapido, ida y vuelta, y mide la separacion real entre cuadros del inicio y el retraso del primer cuadro
case "$(dumpsys activity activities 2>/dev/null | grep -m1 topResumedActivity)$(dumpsys window 2>/dev/null | grep -m1 -oE 'mDreamingLockscreen=true')" in *Dreaming*) echo "ALTO: bloqueado"; exit 0;; *globallauncher*) ;; *) echo "ALTO: en uso"; exit 0;; esac
L=$(dumpsys SurfaceFlinger --list | grep -E "launcher.Launcher" | grep -E "VRI|BLAST" | sed 's/.*RequestedLayerState{//; s/ parentId.*//; s/}$//' | tail -1); input keyevent HOME; sleep 1.2
for r in $(seq 1 $1); do dumpsys SurfaceFlinger --latency-clear "$L" >/dev/null 2>&1
input swipe 1050 2250 250 2250 90; sleep 0.12; input swipe 1050 2250 250 2250 90; sleep 0.12; input swipe 250 2250 1050 2250 90; sleep 0.12; input swipe 250 2250 1050 2250 90; sleep 0.35
echo "RONDA"; dumpsys SurfaceFlinger --latency "$L"; sleep 0.3; done; echo "CAPA $L"

#!/usr/bin/env bash
# Simula o uso do saquaTV com o controle remoto num emulador de Android TV.
# Cada roteiro aperta teclas, tira fotos da tela e verifica se o app fechou sozinho.
# Uso: run_scenarios.sh <url-da-lista> <pasta-de-saída>
set -u
PKG=com.saquatv.app
URL="$1"
OUT="$2"
mkdir -p "$OUT"
REPORT="$OUT/report.txt"
: > "$REPORT"
CRASHES=0
STEP=0

log() { echo "$*" | tee -a "$REPORT"; }
k() { for code in "$@"; do adb shell input keyevent "$code"; sleep 0.45; done; }
long_ok() { adb shell input keyevent --longpress 23; sleep 1; }
shot() {
  STEP=$((STEP + 1))
  local f; f=$(printf "%s/%02d-%s.png" "$OUT" "$STEP" "$1")
  adb exec-out screencap -p > "$f" 2>/dev/null || true
}
alive() { [ -n "$(adb shell pidof $PKG | tr -d '\r')" ]; }

check() {
  local name="$1"
  sleep 1
  local crash
  crash=$(adb logcat -d -b crash 2>/dev/null | grep -A 40 "FATAL EXCEPTION" || true)
  local anr
  anr=$(adb logcat -d 2>/dev/null | grep -E "ANR in $PKG" || true)
  if [ -n "$crash" ] || [ -n "$anr" ] || ! alive; then
    CRASHES=$((CRASHES + 1))
    log "❌ [$name] o app fechou ou travou"
    [ -n "$crash" ] && log "$crash"
    [ -n "$anr" ] && log "$anr"
    shot "CRASH-$name"
    adb logcat -c -b all || true
    start_app
  else
    log "✅ [$name] ok"
  fi
}

start_app() {
  adb shell am start -W -n $PKG/.MainActivity >/dev/null 2>&1
  sleep 4
}

# Volta para o Início apertando Voltar algumas vezes e reabrindo o app.
home() {
  adb shell am force-stop $PKG
  start_app
}

# Teclas (KEYCODE): 19 ▲  20 ▼  21 ◀  22 ▶  23 OK  4 Voltar  82 Menu  166 CH+  167 CH−  85 ⏯
UP=19; DOWN=20; LEFT=21; RIGHT=22; OK=23; BACK=4; MENU=82; CHUP=166; CHDN=167; PLAYPAUSE=85

adb logcat -c -b all || true

log "== Primeiro acesso: carregando a lista de teste"
adb shell "am start -W -n $PKG/.MainActivity --es qa_playlist '$URL'" >/dev/null
sleep 25
shot "inicio-apos-carregar"
check "primeiro-acesso"

# Menu lateral (de cima para baixo): Início, Buscar, Ao Vivo, Filmes, Séries, Favoritos, Ajustes

log "== Roteiro 1: canal em foco → menu → Ajustes → seta para a direita (bug relatado)"
home
k $OK; sleep 3; shot "aovivo"
k $RIGHT $DOWN $DOWN $DOWN; sleep 1; shot "aovivo-canal-em-foco"
k $LEFT $LEFT; sleep 1; shot "menu-aberto"
k $DOWN $DOWN $DOWN $DOWN; shot "menu-em-ajustes"
k $OK; sleep 2; shot "ajustes"
k $RIGHT; sleep 1; shot "ajustes-direita"
k $DOWN $DOWN $RIGHT $LEFT $UP
check "canal-menu-ajustes-direita"

log "== Roteiro 2: o mesmo vindo de cada tela do menu e voltando ao conteúdo"
home
for target in 1 2 3 4 5 6; do
  k $LEFT; k $UP $UP $UP $UP $UP $UP $UP
  for _ in $(seq 1 $target); do k $DOWN; done
  k $OK; sleep 2; k $RIGHT $DOWN $RIGHT $LEFT
  shot "menu-item-$target"
  check "menu-item-$target"
done

log "== Roteiro 3: assistir canal ao vivo, trocar canal, lista, números, menu de áudio"
home
k $OK; sleep 3; k $RIGHT $DOWN; sleep 2; k $OK; sleep 8; shot "player-aovivo"
k $UP; sleep 3; k $DOWN; sleep 3; k $CHUP; sleep 3; k $CHDN; sleep 3; shot "player-zapping"
k $OK; sleep 1; shot "player-lista"; k $DOWN $DOWN $OK; sleep 4
k 8 9; sleep 3; shot "player-numero"
k $MENU; sleep 1; shot "player-faixas"; k $DOWN $OK $BACK
k $LEFT $RIGHT $PLAYPAUSE $PLAYPAUSE
k $BACK; sleep 2; shot "volta-do-player"
k $DOWN $UP $LEFT
check "player-aovivo"

log "== Roteiro 4: filmes, filtros, assistir, avançar e voltar"
home
k $DOWN; k $RIGHT; sleep 1; k $OK; sleep 3; shot "filmes"
k $RIGHT $RIGHT $DOWN $RIGHT $LEFT; shot "filmes-navegando"
k $OK; sleep 10; shot "player-filme"
k $RIGHT $RIGHT $RIGHT; sleep 2; k $LEFT; k $OK; sleep 1; shot "filme-pausado"; k $OK
k $BACK; sleep 2
k $OK; sleep 2; shot "dialogo-continuar"; k $OK; sleep 5; k $BACK; sleep 2
k $UP $UP $RIGHT $RIGHT $RIGHT $RIGHT; shot "filmes-topo"; k $OK; sleep 2; shot "filtros"
k $DOWN $OK $DOWN $DOWN $DOWN $DOWN $OK; sleep 1; k $BACK; sleep 2; shot "filmes-filtrados"
k $DOWN $DOWN $RIGHT $LEFT
check "filmes"

log "== Roteiro 5: séries, temporadas, episódio, próximo episódio"
home
k $DOWN; k $RIGHT $RIGHT; sleep 1; k $OK; sleep 3; shot "series"
k $OK; sleep 4; shot "serie-detalhe"
k $DOWN $RIGHT $DOWN $RIGHT $RIGHT; shot "serie-episodios"
k $OK; sleep 10; shot "player-episodio"; k $CHUP; sleep 6; k $BACK; sleep 2
k $BACK; sleep 2; shot "volta-series"
check "series"

log "== Roteiro 6: favoritar (segurar OK) e abrir Favoritos"
home
k $OK; sleep 3; k $RIGHT $DOWN; long_ok; k $DOWN; long_ok
k $LEFT $LEFT; k $UP $UP $UP $UP $UP $UP $UP; k $DOWN $DOWN $DOWN $DOWN $DOWN; k $OK; sleep 2; shot "favoritos"
k $RIGHT $OK; sleep 6; k $BACK; sleep 2
check "favoritos"

log "== Roteiro 7: esconder canais — categorias, escolher canais, voltar, salvar"
home
k $OK; sleep 3
for _ in $(seq 1 12); do k $DOWN; done
sleep 1; shot "aovivo-fim-categorias"
k $OK; sleep 2; shot "esconder-passo1"
k $OK; sleep 1; shot "esconder-categoria-desligada"; k $OK
k $RIGHT $OK; sleep 2; shot "esconder-passo2"
k $DOWN $OK $DOWN $OK $DOWN $DOWN; shot "esconder-canais-desmarcados"
k $BACK; sleep 1; shot "esconder-de-volta-passo1"
k $DOWN $DOWN $RIGHT $OK; sleep 1; k $UP $RIGHT $OK; sleep 1; k $BACK
for _ in $(seq 1 30); do k $DOWN; done
k $RIGHT $RIGHT $RIGHT $RIGHT $RIGHT $OK; sleep 2; shot "esconder-salvo"
check "esconder-canais"

log "== Roteiro 8: busca com teclado"
home
k $LEFT; k $UP $UP $UP $UP $UP $UP $UP; k $DOWN $OK; sleep 2
k $RIGHT $OK; sleep 2; adb shell input text "canal"; sleep 2; k $BACK; sleep 1; shot "busca"
k $DOWN $DOWN $RIGHT $OK; sleep 5; k $BACK
check "busca"

log "== Roteiro 9: Ajustes, PIN, atualizar app, trocar lista e cancelar"
home
k $LEFT; k $UP $UP $UP $UP $UP $UP $UP; k $DOWN $DOWN $DOWN $DOWN $DOWN $DOWN $OK; sleep 2
k $RIGHT $DOWN $DOWN; k $OK; sleep 1; shot "pin"; k 8 8 8 8; sleep 1
k $BACK; sleep 1
for _ in $(seq 1 6); do k $DOWN; done; sleep 1; shot "ajustes-fim"
k $UP $UP $UP $UP $UP $UP $UP $UP; k $RIGHT $OK; sleep 2; shot "trocar-lista"; k $BACK; sleep 2
check "ajustes"

log "== Roteiro 10: Voltar repetido em todas as telas (não pode fechar com erro)"
home
k $OK; sleep 2; k $BACK $BACK; start_app; k $DOWN $OK; sleep 2; k $BACK; k $BACK
start_app
check "voltar"

log "== Roteiro 11: macaco (milhares de teclas aleatórias do controle)"
home
adb shell monkey -p $PKG --pct-touch 0 --pct-motion 0 --pct-trackball 0 --pct-pinchzoom 0 --pct-rotation 0 \
  --pct-flip 0 --pct-appswitch 0 --pct-syskeys 2 --pct-nav 70 --pct-majornav 25 --pct-anyevent 3 \
  --throttle 120 -s 1234 4000 > "$OUT/monkey.txt" 2>&1 || true
tail -5 "$OUT/monkey.txt" | tee -a "$REPORT"
check "macaco"

log ""
log "RESULTADO: $CRASHES problema(s) encontrado(s)"
echo "$CRASHES" > "$OUT/crash_count"

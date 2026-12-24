#!/bin/bash
# Arrete les services lances par start-all.sh (l'infrastructure Docker reste active : docker compose down pour l'arreter)
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT" || exit 1
# 1) processus enregistres
for f in .run/*.pid; do
  [ -f "$f" ] || continue
  pid=$(cat "$f"); kill -- -"$pid" 2>/dev/null || kill "$pid" 2>/dev/null
  rm -f "$f"
done
# 2) filet de securite : tout jar du projet ou serveur statique encore actif (pid perdu, ancien lancement...)
pkill -f -- "-jar $ROOT/.*/target/" 2>/dev/null
pkill -f -- "spa-server.py $ROOT" 2>/dev/null
sleep 3
pkill -9 -f -- "-jar $ROOT/.*/target/" 2>/dev/null
echo "services arretes"

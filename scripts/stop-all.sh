#!/bin/bash
# Arrete les services lances par start-all.sh (l'infrastructure Docker reste active : docker compose down pour l'arreter)
cd "$(dirname "$0")/.." || exit 1
for f in .run/*.pid; do
  [ -f "$f" ] || continue
  pid=$(cat "$f"); kill -- -"$pid" 2>/dev/null || kill "$pid" 2>/dev/null
  echo "arrete : $(basename "$f" .pid)"; rm -f "$f"
done

#!/bin/bash
# Demarre l'infrastructure (Docker), les microservices (jars Java) et le front Angular (fichiers statiques).
# Conçu pour une machine modeste (~7 Go) : jars compiles une fois, tas Java limite, demarrage service par service.
# Usage : ./scripts/start-all.sh [--with-bot] [--rebuild]
#   --with-bot  demarre aussi ebank-bot (cle LLM requise, voir README)
#   --rebuild   recompile les jars et le front meme s'ils existent deja
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT" || exit 1
mkdir -p logs .run
WITH_BOT=0; REBUILD=0
for a in "$@"; do [ "$a" = "--with-bot" ] && WITH_BOT=1; [ "$a" = "--rebuild" ] && REBUILD=1; done
JAVA_OPTS="-Xms64m -Xmx220m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"

wait_port() { # $1=port $2=nom
  echo -n "    attente de $2 (port $1)"
  for _ in $(seq 1 120); do (echo > /dev/tcp/localhost/$1) 2>/dev/null && { echo " ok"; return 0; }; echo -n "."; sleep 2; done
  echo " delai depasse"; return 1
}

build() { # $1=dossier : compile le jar une seule fois
  local jar; jar=$(ls "$ROOT/$1"/target/*.jar 2>/dev/null | grep -v original | head -1)
  # recompile si le jar manque ou si une source est plus recente que lui
  if [ $REBUILD -eq 1 ] || [ -z "$jar" ] || [ -n "$(find "$ROOT/$1/src" "$ROOT/$1/pom.xml" -newer "$jar" -type f 2>/dev/null | head -1)" ]; then
    echo "    compilation de $1"
    (cd "$ROOT/$1" && mvn -q -DskipTests package) || { echo "ECHEC de la compilation de $1"; exit 1; }
  fi
}

start() { # $1=dossier $2=port
  if [ -f ".run/$1.pid" ] && kill -0 "$(cat .run/$1.pid)" 2>/dev/null; then echo "    $1 deja demarre"; return; fi
  build "$1"
  local jar; jar=$(ls "$ROOT/$1"/target/*.jar | grep -v original | head -1)
  ( cd "$ROOT/$1" || exit 1; setsid nohup java $JAVA_OPTS -jar "$jar" > "$ROOT/logs/$1.log" 2>&1 < /dev/null & echo $! > "$ROOT/.run/$1.pid" )
  echo "    $1 demarre (logs/$1.log)"
  wait_port "$2" "$1"
}

echo "==> Infrastructure Docker (Postgres, Kafka, Keycloak)"
docker compose up -d || exit 1
echo -n "    attente de Keycloak"
until curl -sf http://localhost:8180/realms/ebank >/dev/null; do echo -n "."; sleep 3; done; echo " ok"

echo "==> Microservices"
start discovery-service 8761
start customer-service 8056
start ebank-service 8057
start credit-service 8060
start notification-service 8061
start audit-service 8062
start gateway-service 9999
[ $WITH_BOT -eq 1 ] && start ebank-bot 8058

echo "==> Front Angular"
DIST="$ROOT/angular-front/dist/angular-front/browser"
if [ $REBUILD -eq 1 ] || [ ! -d "$DIST" ] || [ -n "$(find angular-front/src -newer "$DIST/index.html" -type f 2>/dev/null | head -1)" ]; then
  echo "    compilation du front"
  (cd angular-front && { [ -d node_modules ] || npm install --no-audit --no-fund; } && npx ng build >/dev/null) || { echo "ECHEC de la compilation du front"; exit 1; }
fi
if [ ! -f .run/angular-front.pid ] || ! kill -0 "$(cat .run/angular-front.pid)" 2>/dev/null; then
  ( setsid nohup python3 "$ROOT/scripts/spa-server.py" "$DIST" 4200 > "$ROOT/logs/angular-front.log" 2>&1 < /dev/null & echo $! > "$ROOT/.run/angular-front.pid" )
fi
echo
echo "Application : http://localhost:4200   (Eureka : http://localhost:8761, Keycloak : http://localhost:8180)"
echo "Patientez ~30 secondes que les services s'enregistrent dans Eureka."

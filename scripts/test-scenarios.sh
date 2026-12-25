#!/bin/bash
# Scenarios de verification de l'API (securite, depot, decision, notification, audit).
# Prerequis : docker compose up -d + les services demarres (voir README).
# Usage : ./scripts/test-scenarios.sh
GW=${GW:-http://localhost:9999}
KC=${KC:-http://localhost:8180/realms/ebank/protocol/openid-connect/token}
ok=0; ko=0

token() { # $1=utilisateur (mot de passe = <utilisateur>123)
  curl -s -d "grant_type=password&client_id=ebank-angular&username=$1&password=${1}123" "$KC" \
    | python3 -c 'import sys,json; print(json.load(sys.stdin)["access_token"])'
}
code() { # $1=methode $2=token $3=url [$4=body]
  curl -s -m 30 -o /tmp/ebank_last.json -w "%{http_code}" -X "$1" -H "Authorization: Bearer $2" \
       -H "Content-Type: application/json" ${4:+-d "$4"} "$3"
}
field() { python3 -c "import json; print(json.load(open('/tmp/ebank_last.json'))$1)"; }
check() { # $1=libelle $2=attendu $3=obtenu
  if [ "$2" = "$3" ]; then echo "  [OK] $1"; ok=$((ok+1)); else echo "  [KO] $1 (attendu $2, obtenu $3)"; ko=$((ko+1)); fi
}

echo "== Jetons Keycloak"
C1=$(token hicham); C2=$(token yassmine); ADV=$(token conseiller1)
[ -n "$C1" ] && [ -n "$C2" ] && [ -n "$ADV" ] && echo "  jetons obtenus" || { echo "  Keycloak indisponible"; exit 1; }

echo "== Acces sans jeton"
check "sans jeton -> 401" 401 "$(curl -s -o /dev/null -w '%{http_code}' $GW/CREDIT-SERVICE/credits/me)"

echo "== Depot par hicham (canal Angular)"
check "hicham depose -> 201" 201 "$(code POST $C1 $GW/CREDIT-SERVICE/credits '{"amount":50000,"durationMonths":24}')"
REF=$(field "['reference']"); echo "  reference: $REF"; check "statut PENDING" PENDING "$(field "['status']")"
check "montant invalide -> 400" 400 "$(code POST $C1 $GW/CREDIT-SERVICE/credits '{"amount":10,"durationMonths":24}')"
check "un conseiller ne depose pas -> 403" 403 "$(code POST $ADV $GW/CREDIT-SERVICE/credits '{"amount":50000,"durationMonths":24}')"

echo "== Isolation entre clients"
check "hicham lit sa demande -> 200" 200 "$(code GET $C1 $GW/CREDIT-SERVICE/credits/$REF)"
check "yassmine lit la demande de hicham -> 403" 403 "$(code GET $C2 $GW/CREDIT-SERVICE/credits/$REF)"
code GET $C2 $GW/CREDIT-SERVICE/credits/me >/dev/null; check "yassmine ne voit aucune demande de hicham" 0 "$(python3 -c "import json;print(sum(1 for r in json.load(open('/tmp/ebank_last.json')) if r['reference']=='$REF'))")"
check "hicham sur le tableau de bord -> 403" 403 "$(code GET $C1 $GW/CREDIT-SERVICE/credits/stats)"
check "hicham liste toutes les demandes -> 403" 403 "$(code GET $C1 $GW/CREDIT-SERVICE/credits)"
check "hicham prend une decision -> 403" 403 "$(code PUT $C1 $GW/CREDIT-SERVICE/credits/$REF/decision '{"decision":"ACCEPTED"}')"
check "hicham sur les comptes -> 403" 403 "$(code GET $C1 $GW/EBANK-SERVICE/accounts)"
check "/mcp non expose par la Gateway -> 403" 403 "$(code POST $ADV $GW/EBANK-SERVICE/mcp '{}')"

echo "== Traitement par le conseiller"
check "conseiller voit la demande -> 200" 200 "$(code GET $ADV $GW/CREDIT-SERVICE/credits/$REF)"
check "refus sans motif -> 400" 400 "$(code PUT $ADV $GW/CREDIT-SERVICE/credits/$REF/decision '{"decision":"REFUSED"}')"
check "acceptation -> 200" 200 "$(code PUT $ADV $GW/CREDIT-SERVICE/credits/$REF/decision '{"decision":"ACCEPTED","reason":"Dossier complet"}')"
check "statut ACCEPTED" ACCEPTED "$(field "['status']")"
check "decision definitive -> 409" 409 "$(code PUT $ADV $GW/CREDIT-SERVICE/credits/$REF/decision '{"decision":"REFUSED","reason":"x"}')"
check "tableau de bord -> 200" 200 "$(code GET $ADV $GW/CREDIT-SERVICE/credits/stats)"; echo "  stats: $(cat /tmp/ebank_last.json)"

echo "== Notification (Kafka) et audit"
sleep 4
code GET $C1 $GW/NOTIFICATION-SERVICE/notifications/me >/dev/null
check "hicham recoit 1 notification pour $REF" 1 "$(python3 -c "import json;print(sum(1 for n in json.load(open('/tmp/ebank_last.json')) if n['reference']=='$REF'))")"
code GET $C2 $GW/NOTIFICATION-SERVICE/notifications/me >/dev/null
check "yassmine ne voit pas cette notification" 0 "$(python3 -c "import json;print(sum(1 for n in json.load(open('/tmp/ebank_last.json')) if n['reference']=='$REF'))")"
code GET $ADV $GW/AUDIT-SERVICE/audit/$REF >/dev/null
check "audit : 2 entrees (depot + decision)" 2 "$(python3 -c "import json;print(len(json.load(open('/tmp/ebank_last.json'))))")"
check "hicham sur l'audit -> 403" 403 "$(code GET $C1 $GW/AUDIT-SERVICE/audit/$REF)"

echo; echo "Resultat : $ok OK, $ko KO"; [ $ko -eq 0 ]

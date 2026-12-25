#!/usr/bin/env python3
"""Verifie le parcours Telegram cote serveur, sans compte Telegram :
securite du endpoint MCP, association du compte, validation, depot, isolation, audit.
Les outils MCP sont appeles comme le fait le bot (jeton du compte de service Keycloak "ebank-bot").
Prerequis : docker compose up + services demarres. Usage : python3 scripts/test-telegram.py"""
import json, sys, urllib.parse, urllib.request, urllib.error

GW = "http://localhost:9999"
CREDIT = "http://localhost:8060"
KC = "http://localhost:8180/realms/ebank/protocol/openid-connect/token"
ok = ko = 0


def http(method, url, token=None, body=None, headers=None):
    h = {"Content-Type": "application/json", **(headers or {})}
    if token:
        h["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=json.dumps(body).encode() if body is not None else None, headers=h, method=method)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, r.read().decode(), dict(r.headers)
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode(), dict(e.headers)


def form_token(data):
    req = urllib.request.Request(KC, data=urllib.parse.urlencode(data).encode())
    return json.load(urllib.request.urlopen(req, timeout=20))["access_token"]


def user_token(u):
    return form_token({"grant_type": "password", "client_id": "ebank-angular", "username": u, "password": u + "123"})


def check(label, cond):
    global ok, ko
    print(("  [OK] " if cond else "  [KO] ") + label)
    ok, ko = (ok + 1, ko) if cond else (ok, ko + 1)


class Mcp:
    """Client MCP minimal (HTTP streamable) : initialize puis tools/call."""
    def __init__(self, token):
        self.token, self.n = token, 0
        h = {"Accept": "application/json, text/event-stream"}
        s, b, hd = http("POST", CREDIT + "/mcp", token, self._msg("initialize", {
            "protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "test", "version": "1"}}), h)
        self.status = s
        self.sid = next((v for k, v in hd.items() if k.lower() == "mcp-session-id"), None)
        if s == 200 and self.sid:
            http("POST", CREDIT + "/mcp", token, {"jsonrpc": "2.0", "method": "notifications/initialized"},
                 {**h, "Mcp-Session-Id": self.sid})

    def _msg(self, method, params):
        self.n += 1
        return {"jsonrpc": "2.0", "id": self.n, "method": method, "params": params}

    def call(self, tool, **args):
        h = {"Accept": "application/json, text/event-stream", "Mcp-Session-Id": self.sid}
        s, b, _ = http("POST", CREDIT + "/mcp", self.token, self._msg("tools/call", {"name": tool, "arguments": args}), h)
        payload = b
        for line in b.splitlines():           # reponse eventuellement au format SSE
            if line.startswith("data:"):
                payload = line[5:].strip()
        res = json.loads(payload)["result"]
        return json.loads(res["content"][0]["text"])


def my_credits(tok):
    return json.loads(http("GET", GW + "/CREDIT-SERVICE/credits/me", tok)[1])


print("== Securite du endpoint /mcp de credit-service")
C1, C2, ADV = user_token("client1"), user_token("client2"), user_token("conseiller1")
BOT = form_token({"grant_type": "client_credentials", "client_id": "ebank-bot", "client_secret": "ebank-bot-secret-demo"})
init = {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-03-26", "capabilities": {},
        "clientInfo": {"name": "t", "version": "1"}}}
acc = {"Accept": "application/json, text/event-stream"}
check("sans jeton -> 401", http("POST", CREDIT + "/mcp", None, init, acc)[0] == 401)
check("jeton d'un client -> 403", http("POST", CREDIT + "/mcp", C1, init, acc)[0] == 403)
check("jeton d'un conseiller -> 403", http("POST", CREDIT + "/mcp", ADV, init, acc)[0] == 403)
check("via la Gateway (/mcp) -> 403", http("POST", GW + "/CREDIT-SERVICE/mcp", BOT, init, acc)[0] == 403)
mcp = Mcp(BOT)
check("compte de service du bot -> accepte", mcp.status == 200 and mcp.sid is not None)
check("client1 ne peut pas utiliser l'assistant IA (/EBANK-BOT) -> 403", http("GET", GW + "/EBANK-BOT/chat?query=liste", C1)[0] == 403)

print("== Association du compte Telegram")
T1, T2 = 910001, 910002
check("compte non associe : statut", mcp.call("telegram_link_status", telegramId=T1)["ok"] is False)
r = mcp.call("telegram_submit_credit_request", telegramId=T1, amount=50000, durationMonths=24)
check("compte non associe : depot refuse", r["ok"] is False)
check("code invalide refuse", mcp.call("telegram_link_account", telegramId=T1, code="ZZZZZZZZ")["ok"] is False)
before = len(my_credits(C1))
link = json.loads(http("POST", GW + "/CREDIT-SERVICE/telegram/link-code", C1, {})[1])
code = link["code"]
check("lien profond Telegram (QR code) : https://t.me/<bot>?start=<code>",
      (link.get("deepLink") or "").startswith("https://t.me/") and link["deepLink"].endswith("?start=" + code))
check("un conseiller ne genere pas de code -> 403", http("POST", GW + "/CREDIT-SERVICE/telegram/link-code", ADV, {})[0] == 403)
check("association avec le bon code", mcp.call("telegram_link_account", telegramId=T1, code=code)["ok"] is True)
check("code a usage unique : reutilisation refusee", mcp.call("telegram_link_account", telegramId=T2, code=code)["ok"] is False)
check("statut cote Angular : associe", json.loads(http("GET", GW + "/CREDIT-SERVICE/telegram/link", C1)[1])["linked"] is True)

print("== Depot via MCP (apres confirmation cote bot)")
check("montant 10 refuse", mcp.call("telegram_submit_credit_request", telegramId=T1, amount=10, durationMonths=24)["ok"] is False)
check("duree 2 mois refusee", mcp.call("telegram_submit_credit_request", telegramId=T1, amount=50000, durationMonths=2)["ok"] is False)
check("aucune demande creee par les refus", len(my_credits(C1)) == before)
r = mcp.call("telegram_submit_credit_request", telegramId=T1, amount=75000, durationMonths=36)
check("depot valide -> reference", r["ok"] is True and (r["reference"] or "").startswith("CR-"))
REF = r["reference"]; print("  reference :", REF)
mine = my_credits(C1)
row = next((c for c in mine if c["reference"] == REF), None)
check("la demande apparait dans l'espace Angular de client1", row is not None and len(mine) == before + 1)
check("canal TELEGRAM, statut PENDING, bon client", row and row["channel"] == "TELEGRAM" and row["status"] == "PENDING" and row["customerName"] == "Amine Benali")
check("client2 ne peut pas la lire (403)", http("GET", GW + "/CREDIT-SERVICE/credits/" + REF, C2)[0] == 403)
check("client2 ne la voit pas dans ses demandes", all(c["reference"] != REF for c in my_credits(C2)))
check("le conseiller la voit", http("GET", GW + "/CREDIT-SERVICE/credits/" + REF, ADV)[0] == 200)

print("== Decision et propagation (meme flux que le canal Angular)")
check("decision du conseiller", http("PUT", GW + f"/CREDIT-SERVICE/credits/{REF}/decision", ADV, {"decision": "ACCEPTED", "reason": "Dossier Telegram valide"})[0] == 200)
import time; time.sleep(4)
notifs = json.loads(http("GET", GW + "/NOTIFICATION-SERVICE/notifications/me", C1)[1])
check("notification recue par client1", sum(1 for n in notifs if n["reference"] == REF) == 1)
audit = json.loads(http("GET", GW + "/AUDIT-SERVICE/audit/" + REF, ADV)[1])
check("audit : depot (TELEGRAM) + decision", [a["type"] for a in audit] == ["CREDIT_CREATED", "CREDIT_DECIDED"] and audit[0]["channel"] == "TELEGRAM")
stats = json.loads(http("GET", GW + "/CREDIT-SERVICE/credits/stats", ADV)[1])
check("tableau de bord : compteurs communs aux deux canaux", stats["total"] >= 1 and stats["accepted"] >= 1)

print("== Chat integre a Angular (meme conversation que Telegram)")
WEB = GW + "/EBANK-BOT/web-chat/message"
def say(tok, text):
    st, body, _ = http("POST", WEB, tok, {"text": text})
    return st, (json.loads(body) if st == 200 else None)
check("sans jeton -> 401", http("POST", WEB, None, {"text": "/credit"})[0] == 401)
check("direct sur le bot sans jeton -> 401", http("POST", "http://localhost:8058/web-chat/message", None, {"text": "/credit"})[0] == 401)
check("conseiller -> 403", http("POST", WEB, ADV, {"text": "/credit"})[0] == 403)
st, r = say(C2, "/credit")
check("client2 (non associe) : pas de depot possible", st == 200 and r["linked"] is False)
before = len(my_credits(C1))
check("client1 : /credit demande le montant", "montant" in say(C1, "/credit")[1]["reply"].lower())
check("client1 : montant invalide refuse", "invalide" in say(C1, "10")[1]["reply"].lower())
say(C1, "60000")
rep = say(C1, "12")[1]["reply"]
check("client1 : recapitulatif avant confirmation", "OUI" in rep and "60" in rep)
check("rien n'est cree avant le OUI", len(my_credits(C1)) == before)
rep = say(C1, "OUI")[1]["reply"]
check("client1 : OUI -> reference", "CR-" in rep)
mine = my_credits(C1)
check("la demande est dans l'espace du client, canal TELEGRAM", len(mine) == before + 1 and any(c["channel"] == "TELEGRAM" and c["reference"] in rep for c in mine))
check("/lier refuse depuis le chat web", "deja associe" in say(C1, "/lier ABCD2345")[1]["reply"].lower())
check("message vide -> 400", http("POST", WEB, C1, {"text": " "})[0] == 400)

print("== Dissociation")
check("dissociation par le client", http("DELETE", GW + "/CREDIT-SERVICE/telegram/link", C1)[0] == 200)
check("depot refuse apres dissociation", mcp.call("telegram_submit_credit_request", telegramId=T1, amount=50000, durationMonths=24)["ok"] is False)

print(f"\nResultat : {ok} OK, {ko} KO")
sys.exit(1 if ko else 0)

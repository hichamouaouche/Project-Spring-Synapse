#!/usr/bin/env python3
"""Serveur statique minimal pour l'application Angular compilee (repli sur index.html pour les routes Angular).
Usage : spa-server.py <dossier> <port>"""
import http.server, os, sys

root, port = os.path.abspath(sys.argv[1]), int(sys.argv[2])

class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **k):
        super().__init__(*a, directory=root, **k)

    def do_GET(self):
        path = self.translate_path(self.path.split("?")[0])
        if not os.path.exists(path):
            self.path = "/index.html"
        super().do_GET()

    def log_message(self, *a):
        pass

http.server.ThreadingHTTPServer(("", port), Handler).serve_forever()

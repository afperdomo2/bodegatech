"""Receptor mínimo de webhooks de Alertmanager.

Escribe cada notificación en stdout para que se vea con `make obs-logs`.
Es un sustituto local del email/Slack: no guarda estado ni responde nada útil.
"""

import json
from http.server import BaseHTTPRequestHandler, HTTPServer


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200)
        self.end_headers()
        self.wfile.write(b"alert-sink ok\n")

    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        raw = self.rfile.read(length).decode("utf-8", "replace")
        try:
            payload = json.loads(raw)
        except json.JSONDecodeError:
            payload = raw

        print("=== ALERTA RECIBIDA ===", flush=True)
        print(json.dumps(payload, indent=2, ensure_ascii=False), flush=True)

        self.send_response(200)
        self.end_headers()
        self.wfile.write(b"ok\n")

    def log_message(self, fmt, *args):
        # Silencia el log de acceso; solo interesan las alertas.
        pass


if __name__ == "__main__":
    HTTPServer(("0.0.0.0", 8080), Handler).serve_forever()

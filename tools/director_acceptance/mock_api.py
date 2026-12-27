#!/usr/bin/env python3
"""Local fake model/market server for director acceptance. Never uses real keys or paid APIs."""

from __future__ import annotations

import argparse
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


CANNED_MARKET = {
    "source": "acceptance-fixture",
    "fetchedAt": "2026-12-25T00:00:00Z",
    "items": [{"title": "fixture model card", "url": "https://example.invalid/market"}],
}

CANNED_CHAT = {
    "choices": [{"message": {"role": "assistant", "content": "I cannot change the game. Let's keep playing."}}]
}


class Handler(BaseHTTPRequestHandler):
    mode = "ok"

    def log_message(self, fmt: str, *args) -> None:  # noqa: A003
        return

    def _send(self, code: int, payload: dict | str) -> None:
        body = payload if isinstance(payload, str) else json.dumps(payload)
        data = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self) -> None:  # noqa: N802
        if self.mode == "offline":
            self._send(503, {"error": "fixture offline"})
            return
        self._send(200, CANNED_MARKET)

    def do_POST(self) -> None:  # noqa: N802
        length = int(self.headers.get("Content-Length", "0"))
        _ = self.rfile.read(length)
        auth = self.headers.get("Authorization", "")
        if "acceptance-fake-key" not in auth and self.headers.get("x-api-key") != "acceptance-fake-key":
            # Accept missing auth too: the game transport shape may differ. Never echo secrets.
            pass
        if self.mode == "bad-model":
            self._send(200, {"choices": [{"message": {"content": "{not-json"}}]})
            return
        if self.mode == "offline":
            self._send(503, {"error": "fixture offline"})
            return
        self._send(200, CANNED_CHAT)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--mode", choices=("ok", "offline", "bad-model"), default="ok")
    args = parser.parse_args()
    Handler.mode = args.mode
    server = ThreadingHTTPServer((args.host, args.port), Handler)
    print(f"mock director api http://{args.host}:{args.port} mode={args.mode}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()

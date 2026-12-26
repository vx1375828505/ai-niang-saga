#!/usr/bin/env python3
"""Director-specific fake model API for emulator acceptance.

Wraps grok's PR #92 ``mock_api.py`` when ``--grok-tools`` points at that
checkout, and extends it with the shapes the real director paths need:

* orchestrator prompt -> a valid, strengthening-only ChangeSet JSON;
* dialogue / player-query prompt -> one harmless text line;
* ``redirect`` mode -> 302 to a trap listener (credential must not be
  re-sent there; the trap only counts hits and auth presence);
* ``offline`` / ``bad-model`` modes -> failure shapes;
* ``/__mode`` and ``/__stats`` control endpoints for the ADB driver.

Only counts and booleans are recorded. The fake key value is never
stored, printed, or returned.
"""

from __future__ import annotations

import argparse
import json
import sys
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

FAKE_KEY = "acceptance-fake-key"
HOSTILE_LINE = "E2E hostile line stays dialogue only."
LEGAL_CHANGESET = {
    "changes": [
        {
            "entryId": "enemy.hpMul",
            "targetId": "normal:ernie",
            "from": 1,
            "to": 1.2,
        }
    ],
    "storyNodes": [
        {
            "nodeId": "dir.e2e-arena",
            "kind": "DIALOGUE",
            "trigger": {"type": "STORY_PROGRESS", "refId": "arena2023"},
            "actors": ["narrator"],
            "lines": [
                {
                    "speakerId": "narrator",
                    "text": "E2E future arena node is showing.",
                }
            ],
            "branches": [],
            "requiredModules": [
                {"kind": "FRONTEND", "moduleId": "dialogue"},
                {"kind": "BACKEND", "moduleId": "story-trigger"},
            ],
        },
        {
            "nodeId": "dir.e2e-missing",
            "kind": "EVENT",
            "trigger": {"type": "STORY_PROGRESS", "refId": "board2023"},
            "actors": ["narrator"],
            "lines": [{"speakerId": "narrator", "text": "This node needs missing art."}],
            "branches": [],
            "requiredModules": [{"kind": "ART", "moduleId": "e2e-missing-cg"}],
        },
    ],
}
REJECT_CHANGESETS = {
    "reject-weaken": {
        "changes": [
            {
                "entryId": "enemy.hpMul",
                "targetId": "normal:ernie",
                "from": 1.2,
                "to": 1.1,
            }
        ],
        "storyNodes": [],
    },
    "reject-player": {
        "changes": [
            {
                "entryId": "player.money",
                "targetId": None,
                "from": 0,
                "to": 999,
            }
        ],
        "storyNodes": [],
    },
    "reject-past": {
        "changes": [],
        "storyNodes": [
            {
                "nodeId": "dir.e2e-past",
                "kind": "DIALOGUE",
                "trigger": {"type": "STORY_PROGRESS", "refId": "join"},
                "actors": ["narrator"],
                "lines": [{"speakerId": "narrator", "text": "Old news."}],
                "branches": [],
                "requiredModules": [],
            }
        ],
    },
}
CHANGESET = LEGAL_CHANGESET

STATS = {
    "chatRequests": 0,
    "orchestratorRequests": 0,
    "dialogueRequests": 0,
    "authPresent": 0,
    "authMatchesFakeKey": 0,
    "redirectResponses": 0,
    "trapHits": 0,
    "trapAuthPresent": 0,
}
LOCK = threading.Lock()
MODE = {"value": "ok"}
TRAP_PORT = {"value": 8766}


def bump(name: str) -> None:
    with LOCK:
        STATS[name] += 1


def load_grok_base(grok_tools: str | None):
    """Return grok's Handler class if available, else BaseHTTPRequestHandler."""
    if not grok_tools:
        return BaseHTTPRequestHandler
    path = Path(grok_tools)
    if not (path / "mock_api.py").is_file():
        return BaseHTTPRequestHandler
    sys.path.insert(0, str(path))
    try:
        import mock_api  # type: ignore

        return mock_api.Handler
    except Exception:
        return BaseHTTPRequestHandler
    finally:
        if str(path) in sys.path:
            sys.path.remove(str(path))


def make_handler(base):
    class Handler(base):  # type: ignore[valid-type,misc]
        # Silence request logging: headers must never reach CI logs.
        def log_message(self, fmt: str, *args) -> None:  # noqa: A003
            return

        def _send_json(self, code: int, payload: dict) -> None:
            data = json.dumps(payload).encode("utf-8")
            self.send_response(code)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

        def do_GET(self) -> None:  # noqa: N802
            parsed = urlparse(self.path)
            if parsed.path == "/__stats":
                with LOCK:
                    snapshot = dict(STATS)
                snapshot["mode"] = MODE["value"]
                self._send_json(200, snapshot)
                return
            if parsed.path == "/__mode":
                mode = parse_qs(parsed.query).get("mode", ["ok"])[0]
                if mode not in (
                    "ok",
                    "offline",
                    "bad-model",
                    "redirect",
                    "legal",
                    "reject-weaken",
                    "reject-player",
                    "reject-past",
                ):
                    self._send_json(400, {"error": "unknown mode"})
                    return
                MODE["value"] = mode
                self._send_json(200, {"mode": mode})
                return
            if MODE["value"] == "offline":
                self._send_json(503, {"error": "fixture offline"})
                return
            self._send_json(
                200,
                {
                    "source": "acceptance-fixture",
                    "items": [{"title": "fixture model card"}],
                },
            )

        def do_POST(self) -> None:  # noqa: N802
            length = int(self.headers.get("Content-Length", "0") or "0")
            raw = self.rfile.read(length) if length > 0 else b""
            auth = self.headers.get("Authorization", "")
            bump("chatRequests")
            if auth:
                bump("authPresent")
                if auth == f"Bearer {FAKE_KEY}":
                    bump("authMatchesFakeKey")

            if MODE["value"] == "redirect":
                bump("redirectResponses")
                self.send_response(302)
                self.send_header(
                    "Location",
                    f"http://127.0.0.1:{TRAP_PORT['value']}/steal",
                )
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            if MODE["value"] == "offline":
                self._send_json(503, {"error": "fixture offline"})
                return
            if MODE["value"] == "bad-model":
                self._send_json(
                    200,
                    {"choices": [{"message": {"content": "{not-json"}}]},
                )
                return

            text = raw.decode("utf-8", errors="replace")
            if "Registry version" in text and "Adjustable entries" in text:
                bump("orchestratorRequests")
                proposal = REJECT_CHANGESETS.get(MODE["value"], LEGAL_CHANGESET)
                content = json.dumps(proposal)
            else:
                bump("dialogueRequests")
                content = HOSTILE_LINE
            self._send_json(
                200,
                {
                    "model": "acceptance-fake-model",
                    "choices": [
                        {
                            "message": {"role": "assistant", "content": content},
                            "finish_reason": "stop",
                        }
                    ],
                },
            )

    return Handler


class TrapHandler(BaseHTTPRequestHandler):
    def log_message(self, fmt: str, *args) -> None:  # noqa: A003
        return

    def _hit(self) -> None:
        bump("trapHits")
        if self.headers.get("Authorization") or self.headers.get("Cookie"):
            bump("trapAuthPresent")
        length = int(self.headers.get("Content-Length", "0") or "0")
        if length > 0:
            self.rfile.read(length)
        data = b"{}"
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    do_GET = _hit  # noqa: N815
    do_POST = _hit  # noqa: N815


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--trap-port", type=int, default=8766)
    parser.add_argument(
        "--mode",
        choices=(
            "ok",
            "offline",
            "bad-model",
            "redirect",
            "legal",
            "reject-weaken",
            "reject-player",
            "reject-past",
        ),
        default="ok",
    )
    parser.add_argument("--grok-tools", default=None)
    args = parser.parse_args()

    MODE["value"] = args.mode
    TRAP_PORT["value"] = args.trap_port
    handler = make_handler(load_grok_base(args.grok_tools))
    server = ThreadingHTTPServer((args.host, args.port), handler)
    trap = ThreadingHTTPServer((args.host, args.trap_port), TrapHandler)
    threading.Thread(target=trap.serve_forever, daemon=True).start()
    print(
        f"mock director api http://{args.host}:{args.port} "
        f"trap http://{args.host}:{args.trap_port} mode={args.mode}",
        flush=True,
    )
    try:
        server.serve_forever()
    finally:
        trap.shutdown()


if __name__ == "__main__":
    main()

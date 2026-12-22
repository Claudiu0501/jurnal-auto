#!/usr/bin/env python3
"""JurnalAuto PC backup receiver.

Listens for UDP discovery on port 48765 and accepts HTTP POST /backup on 48766.
Uses only the Python 3 standard library.
"""

from __future__ import annotations

import argparse
import base64
import json
import os
import socket
import threading
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

DISCOVER_PORT = 48765
HTTP_PORT = 48766
DISCOVER_PAYLOAD = b"JURNALAUTO_DISCOVER"
DEFAULT_KEY = "jurnalauto-backup"
DEFAULT_DIR = Path.home() / "Documents" / "JurnalAuto Backup"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="JurnalAuto Wi-Fi backup receiver")
    parser.add_argument("--dir", default=str(DEFAULT_DIR), help="Folder for backup files")
    parser.add_argument("--key", default=DEFAULT_KEY, help="Shared backup key / PIN")
    parser.add_argument("--discover-port", type=int, default=DISCOVER_PORT)
    parser.add_argument("--http-port", type=int, default=HTTP_PORT)
    return parser.parse_args()


class BackupStore:
    def __init__(self, directory: Path, key: str) -> None:
        self.directory = directory
        self.key = key
        self.directory.mkdir(parents=True, exist_ok=True)

    def save(self, payload: dict) -> dict:
        stamp = datetime.now().strftime("%Y-%m-%d")
        backup = payload.get("backupJson", payload)
        csv_text = payload.get("danishCsv", "")
        pdf_b64 = payload.get("danishPdfBase64", "") or ""
        dated_json = self.directory / f"JurnalAuto_backup_{stamp}.json"
        latest_json = self.directory / "JurnalAuto_latest.json"
        csv_path = self.directory / f"Koerebog_{stamp}.csv"
        pdf_path = self.directory / f"Koerebog_{stamp}.pdf"
        latest_pdf = self.directory / "Koerebog_latest.pdf"
        encoded = json.dumps(backup, ensure_ascii=False, indent=2)
        dated_json.write_text(encoded, encoding="utf-8")
        latest_json.write_text(encoded, encoding="utf-8")
        if csv_text:
            csv_path.write_text(csv_text, encoding="utf-8")
        pdf_saved = ""
        if isinstance(pdf_b64, str) and pdf_b64.strip():
            pdf_bytes = base64.b64decode(pdf_b64, validate=False)
            pdf_path.write_bytes(pdf_bytes)
            latest_pdf.write_bytes(pdf_bytes)
            pdf_saved = str(pdf_path)
        return {
            "ok": True,
            "json": str(dated_json),
            "latest": str(latest_json),
            "csv": str(csv_path) if csv_text else "",
            "pdf": pdf_saved,
        }


def discovery_loop(port: int, http_port: int, stop: threading.Event) -> None:
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    sock.bind(("0.0.0.0", port))
    sock.settimeout(1.0)
    hostname = socket.gethostname()
    reply = json.dumps(
        {"service": "jurnalauto-backup", "host": hostname, "port": http_port},
        separators=(",", ":"),
    ).encode("utf-8")
    while not stop.is_set():
        try:
            data, addr = sock.recvfrom(2048)
        except socket.timeout:
            continue
        except OSError:
            break
        if data.strip() == DISCOVER_PAYLOAD:
            sock.sendto(reply, addr)
    sock.close()


def make_handler(store: BackupStore):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, format: str, *args) -> None:  # noqa: A003
            print("[%s] %s" % (self.log_date_time_string(), format % args))

        def do_GET(self) -> None:  # noqa: N802
            if self.path in ("/", "/health"):
                body = json.dumps({"ok": True, "service": "jurnalauto-backup"}).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)
                return
            self.send_error(404, "Not found")

        def do_POST(self) -> None:  # noqa: N802
            if self.path != "/backup":
                self.send_error(404, "Not found")
                return
            key = self.headers.get("X-Backup-Key", "")
            if key != store.key:
                self.send_error(401, "Invalid backup key")
                return
            length = int(self.headers.get("Content-Length", "0") or 0)
            raw = self.rfile.read(length)
            try:
                payload = json.loads(raw.decode("utf-8"))
                result = store.save(payload)
            except Exception as exc:  # noqa: BLE001
                self.send_error(400, f"Invalid backup payload: {exc}")
                return
            body = json.dumps(result).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

    return Handler


def main() -> None:
    args = parse_args()
    store = BackupStore(Path(os.path.expanduser(args.dir)), args.key)
    stop = threading.Event()
    thread = threading.Thread(
        target=discovery_loop,
        args=(args.discover_port, args.http_port, stop),
        daemon=True,
    )
    thread.start()
    server = ThreadingHTTPServer(("0.0.0.0", args.http_port), make_handler(store))
    print(f"JurnalAuto backup receiver")
    print(f"  PC name : {socket.gethostname()}")
    print(f"  UDP     : 0.0.0.0:{args.discover_port}")
    print(f"  HTTP    : 0.0.0.0:{args.http_port}/backup")
    print(f"  Folder  : {store.directory}")
    print("Leave this window open while the phone is on the home Wi-Fi.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopping...")
    finally:
        stop.set()
        server.server_close()


if __name__ == "__main__":
    main()

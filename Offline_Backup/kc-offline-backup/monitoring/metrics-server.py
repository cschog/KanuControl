#!/usr/bin/env python3
"""Read-only status endpoint; no mounts, shell commands, credentials or control API."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import time

METRICS = Path('/var/lib/node_exporter/textfile_collector/kc_offline_backup.prom')
ALLOWED = {'192.168.100.35', '192.168.100.2'}


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.client_address[0] not in ALLOWED:
            self.send_error(403)
            return
        if self.path != '/metrics':
            self.send_error(404)
            return
        try:
            if METRICS.is_symlink():
                raise ValueError('Symlinked metric file')
            body = METRICS.read_text() + 'kc_offline_metrics_updated_seconds ' + str(METRICS.stat().st_mtime) + '\n'
            data = body.encode()
        except (OSError, ValueError):
            self.send_error(503)
            return
        self.send_response(200)
        self.send_header('Content-Type', 'text/plain; version=0.0.4')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)


if __name__ == '__main__':
    ThreadingHTTPServer(('192.168.100.2', 9101), Handler).serve_forever()

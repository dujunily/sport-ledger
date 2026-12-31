#!/usr/bin/env python3
"""极简 WebDAV 服务，只为验证动账的坚果云同步链路：
支持 PUT / GET / HEAD / PROPFIND / MKCOL，Basic 认证，目录不存在时返回 409。
用法: python3 scripts/dav_stub.py 8099 user pass /tmp/davroot
"""
import base64
import os
import sys
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8099
USER = sys.argv[2] if len(sys.argv) > 2 else "test"
PASS = sys.argv[3] if len(sys.argv) > 3 else "test"
ROOT = sys.argv[4] if len(sys.argv) > 4 else "/tmp/davroot"

PROPFIND_BODY = b"""<?xml version="1.0" encoding="utf-8"?>
<d:multistatus xmlns:d="DAV:"><d:response><d:href>/</d:href>
<d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
<d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response></d:multistatus>"""


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        sys.stderr.write("[dav] " + (fmt % args) + "\n")

    # ---------- 工具 ----------
    def authed(self):
        h = self.headers.get("Authorization", "")
        if not h.startswith("Basic "):
            return False
        try:
            raw = base64.b64decode(h[6:]).decode()
        except Exception:
            return False
        return raw == f"{USER}:{PASS}"

    def drain(self):
        """认证失败时也要把请求体读掉，否则字节留在连接里会污染下一个请求"""
        n = int(self.headers.get("Content-Length", "0") or 0)
        if n:
            self.rfile.read(n)

    def need_auth(self):
        if self.authed():
            return False
        self.drain()
        self.send_response(401)
        self.send_header("WWW-Authenticate", 'Basic realm="dav"')
        self.send_header("Content-Length", "0")
        self.end_headers()
        return True

    def fs(self):
        # 中文目录名会被客户端 percent-encode，这里要还原
        path = urllib.parse.unquote(self.path.split("?")[0]).lstrip("/")
        full = os.path.normpath(os.path.join(ROOT, path))
        if not full.startswith(os.path.abspath(ROOT)):
            return None
        return full

    def reply(self, code, body=b"", ctype="text/plain", extra=None):
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        if body:
            self.wfile.write(body)

    # ---------- 方法 ----------
    def do_PROPFIND(self):
        if self.need_auth():
            return
        # 请求体里有 XML，不读掉会残留到 keep-alive 连接的下一个请求
        self.drain()
        self.reply(207, PROPFIND_BODY, "application/xml")

    def do_MKCOL(self):
        if self.need_auth():
            return
        f = self.fs()
        if f is None:
            return self.reply(403)
        if os.path.isdir(f):
            return self.reply(405)
        os.makedirs(f, exist_ok=True)
        self.reply(201)

    def do_PUT(self):
        if self.need_auth():
            return
        f = self.fs()
        n = int(self.headers.get("Content-Length", "0"))
        data = self.rfile.read(n) if n else b""
        if f is None:
            return self.reply(403)
        if not os.path.isdir(os.path.dirname(f)):
            return self.reply(409)  # 父目录不存在：让客户端走 MKCOL 重建
        with open(f, "wb") as fh:
            fh.write(data)
        self.reply(201)

    def do_GET(self):
        if self.need_auth():
            return
        f = self.fs()
        if f is None or not os.path.isfile(f):
            return self.reply(404)
        with open(f, "rb") as fh:
            self.reply(200, fh.read(), "application/json")

    def do_HEAD(self):
        if self.need_auth():
            return
        f = self.fs()
        if f is None or not os.path.isfile(f):
            self.send_response(404)
            self.send_header("Content-Length", "0")
            self.end_headers()
            return
        size = os.path.getsize(f)
        self.send_response(200)
        self.send_header("Content-Length", str(size))
        self.end_headers()


if __name__ == "__main__":
    os.makedirs(ROOT, exist_ok=True)
    print(f"[dav] serving {ROOT} on 127.0.0.1:{PORT} user={USER}", flush=True)
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()

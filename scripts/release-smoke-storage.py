#!/usr/bin/env python3
"""Restarts the MINIFIED release build with data already in storage.

A fresh install has nothing saved, so it cannot show that saved data still reads back after R8
(a running timer crashed every start in v1.34.0). It also opens screens that parse their own data.
This signs in against a stand-in server on this
machine, starts a timer, then restarts the app: with the server off (saved numbers), with it on
(all five main tabs, a ticket raised from an asset, a Knowledge Base article), and with a damaged
timer file.

Run by release-smoke.sh after it has installed the release APK on an emulator. Standard library,
openssl and adb only. The damaged-file step needs a rootable image (google_apis).
"""
import hashlib
import json
import os
import re
import ssl
import subprocess
import sys
import tempfile
import threading
import time
import xml.etree.ElementTree as ET
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PKG = "com.foleyit.itflow"
ADB = os.environ.get("ADB", "adb")
PORT = int(os.environ.get("SMOKE_PORT", "18443"))

TICKET = {"id": 1, "number": 1001, "subject": "Smoke ticket", "priority": "Low", "status": "Open",
          "status_color": "#0d6efd", "client": "Smoke Client", "assigned_to": "Smoke Tester",
          "created_at": "2026-01-01 09:00:00", "due_at": None, "resolved_at": None}


def page(*rows):
    return {"data": list(rows), "total": len(rows)}


ANSWERS = {
    "auth": {},
    "branding": {"name": "Smoke MSP", "logo_path": None},
    "dashboard": {"my_open": 1, "all_open": 1, "overdue": 0, "unread": 0, "queue": [TICKET]},
    "tickets": page(TICKET),
    "clients": page({"id": 1, "name": "Smoke Client", "phone": None, "city": None, "state": None,
                     "website": None}),
    "assets": page({"id": 1, "name": "SMOKE-PC", "tag": None, "type": "Desktop", "make": None,
                    "model": None, "serial": None, "os": None, "status": None, "client": "Smoke Client"}),
    "assets/types": ["Desktop"],
    "alerts": page(),
    "notifications": page(),
    "appointments": [{"id": 1, "ticket_id": 1, "number": 1001, "subject": "Smoke appointment",
                      "schedule": "2030-01-01 09:00:00", "schedule_end": None, "onsite": False,
                      "notes": None, "priority": "Low", "status": "Open", "status_color": None,
                      "client": "Smoke Client", "assigned_to": None}],
}


ARTICLE = {"id": 1, "title": "Smoke article", "category_id": 1, "category_name": "Smoke category",
           "client_id": 0, "client_name": None, "client_visible": 0, "updated_at": "2026-01-01 09:00:00"}
ANSWERS.update({
    "assets/1": dict(ANSWERS["assets"]["data"][0], description=None, physical_location=None,
                     location_name=None, location_city=None, location_state=None, contact_name="Smoke Contact",
                     contact_phone=None, created_at=None, purchase_date=None, warranty_expire=None, notes=None),
    "ticket-categories": [{"id": 1, "name": "Smoke category", "color": None}],
    "tickets/2": dict(TICKET, id=2, number=1002, subject="Smoke raised ticket", details="Body",
                      contact_name=None, contact_email=None, contact_phone=None, billable=False, replies=[]),
    "kb/categories": [{"id": 1, "name": "Smoke category", "parent_id": 0, "client_id": 0}],
    "kb/articles": page(ARTICLE),
    "kb/articles/1": dict(ARTICLE, content="<p>Smoke article body</p>",
                          attachments=[{"id": 1, "name": "smoke.pdf", "url": "/uploads/smoke.pdf"}]),
})
RAISED = []  # bodies of the tickets the app created


class Handler(BaseHTTPRequestHandler):
    def reply(self, code, body):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        key = self.path.split("?")[0].split("/api/v1/")[-1]
        self.reply(200, ANSWERS[key]) if key in ANSWERS else self.reply(404, {"error": "not here"})

    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("Content-Length") or 0))
        if self.path.split("?")[0].endswith("/api/v1/tickets"):
            RAISED.append(json.loads(body))
            self.reply(200, {"id": 2})
        elif self.path.split("?")[0].endswith("/api/v1/auth"):
            self.reply(200, {"token": "smoke-token", "user": {
                "id": 1, "name": "Smoke Tester", "email": "smoke@example.com", "type": 1}})
        else:
            self.reply(404, {"error": "not here"})

    def log_message(self, *args):
        pass


def serve(cert, key):
    server = ThreadingHTTPServer(("127.0.0.1", PORT), Handler)
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(cert, key)
    server.socket = context.wrap_socket(server.socket, server_side=True)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server


def adb(*args, check=False):
    return subprocess.run([ADB, *args], capture_output=True, text=True, errors="replace",
                          timeout=120, check=check).stdout


def nodes():
    adb("shell", "rm", "-f", "/sdcard/smoke.xml")
    adb("shell", "uiautomator", "dump", "/sdcard/smoke.xml")
    try:
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/smoke.xml"))
    except ET.ParseError:
        return []
    found = []
    for node in root.iter("node"):
        left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds", "[0,0][0,0]")))
        found.append(((node.get("text") or node.get("content-desc") or ""),
                      node.get("class", ""), (left + right) // 2, (top + bottom) // 2))
    return found


def find(pattern=None, field=False):
    return [n for n in nodes()
            if (not field or n[1].endswith("EditText")) and (pattern is None or re.search(pattern, n[0]))]


def wait(pattern=None, field=False, seconds=60):
    end = time.time() + seconds
    while time.time() < end:
        found = find(pattern, field)
        if found:
            return found
        check_alive()
        time.sleep(2)
    fail(f"never saw {pattern or 'a text field'}; on screen: {[n[0] for n in nodes() if n[0]]}")


def tap(node, pause=2):
    adb("shell", "input", "tap", str(node[2]), str(node[3]))
    time.sleep(pause)


def hide_keyboard():
    # Back with no keyboard showing would leave the screen or close the dialog.
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)


def type_into(node, text):
    tap(node)
    adb("shell", "input", "keyevent", "123")  # end of line
    adb("shell", "input", "text", text)
    time.sleep(2)


def fail(message):
    print(f"FAIL: {message}")
    print(adb("logcat", "-d", "-b", "crash")[:4000])
    sys.exit(1)


def check_alive():
    if f"Process: {PKG}" in adb("logcat", "-d", "-b", "crash"):
        fail("fatal exception in the release build")


def restart():
    adb("shell", "am", "force-stop", PKG)
    adb("logcat", "-b", "all", "-c")
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(8)
    check_alive()


def sign_in(fingerprint):
    type_into(wait(field=True)[0], f"10.0.2.2:{PORT}")
    hide_keyboard()
    tap(wait("^Connect$")[-1], 4)
    # The certificate dialog asks for the last three bytes of the fingerprint.
    tap(wait(field=True)[-1])
    for char in fingerprint[-8:]:
        adb("shell", "input", "text", char)
        time.sleep(0.5)
    hide_keyboard()
    tap(wait("^Trust & Connect$")[-1], 4)
    wait("^Username or email$")
    type_into(wait(field=True)[0], "smoke@example.com")
    type_into(wait(field=True)[1], "smoke-password")
    hide_keyboard()
    tap(wait("^Sign in$")[-1], 6)
    allow = find("^Allow$")
    if allow:
        tap(allow[0], 4)
    wait("^My Queue")


def open_tabs():
    for tab, expected in (("Tickets", "Smoke ticket"), ("Clients", "Smoke Client"), ("Assets", "SMOKE-PC"),
                          ("Appts", "Smoke appointment"), ("Home", "My Queue")):
        tap(max(wait(f"^{tab}$"), key=lambda n: n[3]), 3)
        wait(expected)
        print(f"  {tab}: showed {expected!r}")


def back_until(pattern):
    for _ in range(4):
        if find(pattern):
            return
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
    fail(f"could not get back to {pattern}")


def raise_ticket_from_asset():
    tap(max(wait("^Assets$"), key=lambda n: n[3]), 3)
    tap(wait("SMOKE-PC")[0], 3)
    wait("Smoke Contact")
    tap(wait("^Create ticket for this asset$")[0], 3)
    wait("^SMOKE-PC$")
    type_into(wait(field=True)[0], "Smoke")
    hide_keyboard()
    tap(max(wait("^Create Ticket$"), key=lambda n: n[3]), 6)  # the button, below the screen title
    wait("Smoke raised ticket")
    # The field names the server reads: a shrinker renaming them would send something else.
    if not RAISED or RAISED[-1].get("asset_id") != 1 or "subject" not in RAISED[-1]:
        fail(f"ticket from asset sent {RAISED}")
    print("  ticket from asset: created with the asset")
    back_until("^Menu$")


def open_article():
    tap(wait("^Menu$")[0], 3)
    tap(wait("^Knowledge Base$")[0], 3)
    tap(wait("Smoke article")[0], 4)
    wait("Smoke article body")
    wait("smoke.pdf")
    print("  Knowledge Base: article and attachment shown")


def main():
    with tempfile.TemporaryDirectory() as tmp:
        cert, key = os.path.join(tmp, "cert.pem"), os.path.join(tmp, "key.pem")
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "2",
                        "-subj", "/CN=10.0.2.2", "-addext", "subjectAltName=IP:10.0.2.2",
                        "-keyout", key, "-out", cert], check=True, capture_output=True)
        with open(cert) as handle:
            digest = hashlib.sha256(ssl.PEM_cert_to_DER_cert(handle.read())).hexdigest().upper()
        server = serve(cert, key)

        print("Sign in and start a timer")
        restart()
        sign_in(":".join(digest[i:i + 2] for i in range(0, len(digest), 2)))
        tap(wait("^Start timer on #1001$")[0], 3)
        wait("On the clock")

        # Straight from the first sign-in, with no restart in between: that session saves them too.
        time.sleep(5)

        print("Restart with the server off")
        server.shutdown()
        server.server_close()
        restart()
        wait("On the clock")
        wait("Saved numbers from")

        print("Restart with the server on")
        server = serve(cert, key)
        restart()
        wait("On the clock")
        open_tabs()
        raise_ticket_from_asset()
        open_article()

        print("Restart with a damaged timer file")
        adb("root")
        adb("wait-for-device")
        saved = f"/data/data/{PKG}/shared_prefs/work_clock.xml"
        if "<map>" not in adb("shell", "cat", saved):
            fail(f"cannot read {saved}; this step needs a rootable emulator image")
        adb("shell", "am", "force-stop", PKG)
        owner = adb("shell", "stat", "-c", "%u:%g", saved).strip()
        broken = os.path.join(tmp, "work_clock.xml")
        with open(broken, "w") as handle:
            handle.write('<?xml version="1.0" encoding="utf-8"?>\n<map><string name="state">{not json</string></map>\n')
        adb("push", broken, saved, check=True)
        adb("shell", f"chown {owner} {saved}; restorecon {saved}")
        restart()
        wait("^My Queue")
        server.shutdown()
    print("OK: minified release build restarted with saved data and stayed up")


if __name__ == "__main__":
    main()

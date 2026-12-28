"""Demo prodavnica: drugi klijent PSP-a, nezavisan od parkinga.

Ne deli kod sa ostatkom sistema: sa PSP-om priča samo preko njegovog javnog API-ja za prodavce. Ima
stranicu za kupovinu i prijem webhook-a. Porudžbine drži u memoriji, jer služi samo za demonstraciju.
"""
import base64
import hashlib
import hmac
import html
import json
import os
import ssl
import threading
import urllib.error
import urllib.parse
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = 5176
SECRETS = os.environ.get("SECRETS_DIR", "/run/secrets")
PSP_URL = os.environ.get("PSP_BASE_URL", "https://psp.local:8442")
MERCHANT_ID = os.environ.get("SHOP_MERCHANT_ID", "DEMO-SHOP-01")
WEBHOOK_PATH = "/api/psp/webhook"

PRODUCTS = {"majica": ("Majica", 150000), "solja": ("Šolja", 80000), "privezak": ("Privezak", 30000)}
# Boja pozadine i crtež (SVG, 64 x 64) svakog proizvoda.
PICTURES = {
    "majica": ("#88aaee", '<path d="M22 10 8 18l5 12 7-3v27h24V27l7 3 5-12-14-8c-2 5-18 5-20 0z"/>'),
    "solja": ("#ffd140", '<path d="M44 26h6a7 7 0 0 1 0 18h-6"/><path d="M12 20h32v26a8 8 0 0 1-8 8H20a8 8 0 0 1-8-8z"/>'
                         '<path d="M22 7v7M34 7v7"/>'),
    "privezak": ("#8fd6a0", '<g transform="rotate(-30 32 32)"><rect x="21" y="25" width="22" height="34" rx="5"/>'
                            '<circle cx="32" cy="16" r="12" fill="none"/><path d="M27 43h10M27 50h10"/></g>'),
}
STATIC = {"/shop.css": "text/css; charset=utf-8", "/logo.svg": "image/svg+xml"}
CURRENCY = "RSD"
PAYMENT_TTL = timedelta(minutes=15)
MAX_SKEW = timedelta(minutes=5)
MAX_BODY = 64 * 1024
FINAL = {"SUCCESS": "Plaćanje je uspelo", "FAILED": "Plaćanje nije uspelo",
         "EXPIRED": "Rok za plaćanje je istekao", "ERROR": "Došlo je do greške pri plaćanju"}

orders = {}
lock = threading.Lock()


def secret(name):
    with open(os.path.join(SECRETS, name), encoding="utf-8") as f:
        return f.read().strip()


def now():
    return datetime.now(timezone.utc)


def iso(moment):
    return moment.strftime("%Y-%m-%dT%H:%M:%SZ")


def sign(method, path, timestamp, body):
    canonical = "\n".join([method, path, timestamp, hashlib.sha256(body).hexdigest()])
    return base64.b64encode(hmac.new(API_KEY, canonical.encode(), hashlib.sha256).digest()).decode()


def start_payment(order_id, name, amount):
    """Inicijalizacija plaćanja kod PSP-a; vraća adresu na koju ide kupac."""
    path = "/api/v1/payments"
    created = now()
    body = json.dumps({"merchantOrderId": order_id, "merchantTimestamp": iso(created), "amount": amount,
                       "currency": CURRENCY, "description": name, "expiresAt": iso(created + PAYMENT_TTL)}).encode()
    timestamp = iso(created)
    request = urllib.request.Request(PSP_URL + path, data=body, method="POST", headers={
        "Content-Type": "application/json", "X-Client-Id": MERCHANT_ID, "X-Timestamp": timestamp,
        "X-Signature": sign("POST", path, timestamp, body)})
    with urllib.request.urlopen(request, timeout=10, context=PSP_TLS) as response:
        return json.load(response)["checkoutUrl"]


def is_from_psp(headers, body):
    timestamp = headers.get("X-Timestamp", "")
    try:
        sent = datetime.fromisoformat(timestamp.replace("Z", "+00:00"))
        fresh = abs(now() - sent) <= MAX_SKEW
    except (ValueError, TypeError):
        return False
    expected = sign("POST", WEBHOOK_PATH, timestamp, body)
    return fresh and headers.get("X-Client-Id") == MERCHANT_ID \
        and hmac.compare_digest(expected.encode(), headers.get("X-Signature", "").encode())


def page(title, content, refresh=False, narrow=True):
    reload = '<meta http-equiv="refresh" content="2">' if refresh else ""
    return f"""<!doctype html>
<html lang="sr">
<head>
<meta charset="utf-8">{reload}
<meta name="viewport" content="width=device-width, initial-scale=1">
<link rel="icon" href="/logo.svg">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Space+Grotesk:wght@400;500;700&amp;display=swap">
<link rel="stylesheet" href="/shop.css">
<title>{title} – Demo prodavnica</title>
</head>
<body>
<header><a href="/"><span class="logo">D</span> DEMO PRODAVNICA</a></header>
<main{' class="narrow"' if narrow else ""}><h1>{title}</h1>{content}</main>
</body>
</html>"""


def product_card(key):
    name, amount = PRODUCTS[key]
    color, drawing = PICTURES[key]
    return f"""<form class="card" method="post" action="/kupi">
<div class="picture" style="background:{color}"><svg viewBox="0 0 64 64" fill="#fff" stroke="#000" stroke-width="3"
stroke-linejoin="round" stroke-linecap="round" aria-hidden="true">{drawing}</svg></div>
<div class="info"><h2>{name}</h2><p class="price">{price(amount)}</p>
<button class="button" name="proizvod" value="{key}">Kupi</button></div></form>"""


def notice(text, status=""):
    return f'<div class="box {status}">{text}</div><a class="button" href="/">Nazad u prodavnicu</a>'


def price(amount):
    """Iznos kao u ostalim aplikacijama: 1.500,00 RSD."""
    return f"{amount / 100:,.2f} {CURRENCY}".translate(str.maketrans(",.", ".,"))


class Shop(BaseHTTPRequestHandler):
    timeout = 15

    def do_GET(self):
        url = urllib.parse.urlparse(self.path)
        if url.path == "/":
            cards = "".join(product_card(key) for key in PRODUCTS)
            self.reply(200, page("Proizvodi", f'<p class="lead">Način plaćanja birate na sledećem koraku.</p>'
                                              f'<div class="products">{cards}</div>', narrow=False))
        elif url.path in STATIC:
            with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), url.path[1:]), encoding="utf-8") as f:
                self.reply(200, f.read(), {"Content-Type": STATIC[url.path]})
        elif url.path == "/rezultat":
            self.show_result(urllib.parse.parse_qs(url.query).get("merchantOrderId", [""])[0])
        else:
            self.reply(404, page("Stranica ne postoji", notice("Proverite adresu.")))

    def do_POST(self):
        length = self.headers.get("Content-Length", "")
        if not length.isdigit() or int(length) > MAX_BODY:
            self.reply(413, page("Neispravan zahtev", ""))
            return
        body = self.rfile.read(int(length))
        if self.path == "/kupi":
            self.buy(urllib.parse.parse_qs(body.decode("utf-8", "replace")).get("proizvod", [""])[0])
        elif self.path == WEBHOOK_PATH:
            self.webhook(body)
        else:
            self.reply(404, page("Stranica ne postoji", notice("Proverite adresu.")))

    def buy(self, key):
        if key not in PRODUCTS:
            self.reply(400, page("Nepoznat proizvod", notice("Izaberite proizvod iz prodavnice.")))
            return
        name, amount = PRODUCTS[key]
        order_id = str(uuid.uuid4())
        with lock:
            orders[order_id] = {"name": name, "amount": amount, "status": "PENDING"}
        try:
            checkout_url = start_payment(order_id, name, amount)
        except (urllib.error.URLError, TimeoutError) as e:
            self.log_message("PSP nije prihvatio porudžbinu: %s", e)
            self.reply(503, page("Plaćanje trenutno nije dostupno", notice("Pokušajte ponovo.", "ERROR")))
            return
        self.reply(303, "", {"Location": checkout_url})

    def show_result(self, order_id):
        """Povratak kupca nije dokaz uplate: stranica prikazuje samo ono što je javio webhook."""
        with lock:
            order = dict(orders.get(order_id, {}))
        if not order:
            self.reply(404, page("Porudžbina ne postoji", notice("Prodavnica čuva porudžbine samo dok radi.")))
            return
        title = FINAL.get(order["status"], "Čekamo potvrdu plaćanja…")
        transaction = order.get("transaction")
        details = f"<p>{order['name']}</p><p class='price'>{price(order['amount'])}</p>"
        if order["status"] == "PENDING":
            details += "<p>Stranica se sama osvežava.</p>"
        if transaction:
            details += f"<small>Transakcija: {html.escape(transaction)}</small>"
        self.reply(200, page(title, notice(details, order["status"]), refresh=order["status"] == "PENDING"))

    def webhook(self, body):
        if not is_from_psp(self.headers, body):
            self.reply(401, "")
            return
        message = json.loads(body)
        with lock:
            order = orders.get(message["merchantOrderId"])
            if order and order["status"] == "PENDING":
                paid_exactly = message["amount"] == order["amount"] and message["currency"] == CURRENCY
                order["status"] = message["status"] if message["status"] != "SUCCESS" or paid_exactly else "ERROR"
                order["transaction"] = message.get("globalTransactionId")
        self.reply(204, "")

    def reply(self, status, content, headers=None):
        body = content.encode()
        self.send_response(status)
        if status != 204:
            self.send_header("Content-Length", str(len(body)))
        self.send_header("Content-Security-Policy", "default-src 'none'; img-src 'self'; font-src https://fonts.gstatic.com; "
                         "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; frame-ancestors 'none'")
        for name, value in {"Content-Type": "text/html; charset=utf-8", **(headers or {})}.items():
            self.send_header(name, value)
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    API_KEY = base64.b64decode(secret("psp_api_key"))
    if not API_KEY:
        raise SystemExit("Nedostaje tajna psp_api_key: registrujte prodavnicu u PSP portalu i upišite njen API ključ.")
    PSP_TLS = ssl.create_default_context(cafile=os.path.join(SECRETS, "ca_cert"))
    tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    tls.minimum_version = ssl.TLSVersion.TLSv1_2
    tls.load_cert_chain(os.path.join(SECRETS, "tls_cert"), os.path.join(SECRETS, "tls_key"))
    server = ThreadingHTTPServer(("0.0.0.0", PORT), Shop)
    # TLS rukovanje ide u niti zahteva, pa spor klijent ne zaustavlja prijem ostalih.
    server.socket = tls.wrap_socket(server.socket, server_side=True, do_handshake_on_connect=False)
    print(f"Demo prodavnica radi na portu {PORT}", flush=True)
    server.serve_forever()

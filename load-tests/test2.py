"""Test 2: jedan klijent preopterećuje PSP, a drugi (demo prodavnica) za to vreme normalno prodaje.

Pokreće se kao dva Locust-a, da zagušen napadač ne bi kvario merenje kupaca:
  Buyer    kupuje u demo prodavnici i plaća karticom; meri se vreme odgovora i vreme od plaćanja do webhook-a
  Flooder  u ime parkinga bez pauze šalje inicijalizacije plaćanja
Uputstvo je u README.md.
"""
import base64
import hashlib
import hmac
import json
import os
import time
import uuid

from locust import FastHttpUser, HttpUser, between, constant, events, task

PSP_API = os.environ.get("PSP_API", "https://psp.local:8442")
PSP_WEB = os.environ.get("PSP_WEB", "https://psp.local:5174")
BANK_WEB = os.environ.get("BANK_WEB", "https://bank.local:5175")
SHOP_PUBLIC = "https://shop.local:5176"
SHOP = os.environ.get("SHOP", SHOP_PUBLIC)
MERCHANT_ID = os.environ.get("PSP_MERCHANT_ID", "PARKING-NS-01")
CA_CERT = os.environ.get("CA_CERT", "../infra/secrets/psp-core/ca_cert")
SECRETS = os.environ.get("SECRETS_DIR", "../infra/secrets")
WEBHOOK_TIMEOUT = 60


def iso(moment):
    return time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(moment))


class Flooder(FastHttpUser):
    """Klijent koji šalje onoliko zahteva koliko može; očekuje se 429 za sve preko limita."""
    host = PSP_API
    wait_time = constant(0)
    path = "/api/v1/payments"

    def on_start(self):
        with open(os.path.join(SECRETS, "parking-backend", "psp_hmac_key"), encoding="utf-8") as f:
            self.key = base64.b64decode(f.read())

    @task
    def init(self):
        now = time.time()
        timestamp = iso(now)
        body = json.dumps({"merchantOrderId": f"test2-{uuid.uuid4()}", "merchantTimestamp": timestamp, "amount": 8000,
                           "currency": "RSD", "description": "Test 2", "expiresAt": iso(now + 1500)}).encode()
        canonical = f"POST\n{self.path}\n{timestamp}\n{hashlib.sha256(body).hexdigest()}"
        signature = base64.b64encode(hmac.new(self.key, canonical.encode(), hashlib.sha256).digest()).decode()
        with self.client.post(self.path, data=body, name="NAPAD inicijalizacija", catch_response=True, headers={
                "Content-Type": "application/json", "X-Client-Id": MERCHANT_ID, "X-Timestamp": timestamp,
                "X-Signature": signature}) as response:
            if response.status_code == 429:
                response.failure("429 (kofa je puna)")


class Buyer(HttpUser):
    host = SHOP
    wait_time = between(1, 3)

    def on_start(self):
        self.client.verify = CA_CERT
        pan, holder, expiry, cvv = os.environ["TEST_CARD"].split("|")
        self.card = {"pan": pan, "cardholderName": holder, "expiry": expiry, "cvv": cvv}

    @task
    def buy(self):
        bought = self.client.post("/kupi", {"proizvod": "privezak"}, allow_redirects=False, name="1 kupi (inicijalizacija)")
        if bought.status_code != 303:
            return
        transaction = bought.headers["Location"].rsplit("/", 1)[1]
        self.client.get(f"{PSP_WEB}/api/auth/csrf", name="2 checkout")
        token = self.client.cookies.get("XSRF-TOKEN", domain="") or next(
            (c.value for c in self.client.cookies if c.name == "XSRF-TOKEN"), "")
        chosen = self.client.post(f"{PSP_WEB}/api/checkout/{transaction}/method", json={"code": "CARD"},
                                  headers={"X-XSRF-TOKEN": token}, name="3 izbor kartice")
        if not chosen.ok:
            return
        payment = chosen.json()["redirectUrl"].rsplit("/", 1)[1]
        paid = self.client.post(f"{BANK_WEB}/api/pay/{payment}", json=self.card, name="4 plaćanje u banci")
        if paid.ok:
            self.wait_for_webhook(transaction)

    def wait_for_webhook(self, transaction):
        """Prodavnica ishod zna samo iz webhook-a, pa njena stranica pokazuje kada je stigao."""
        started = time.time()
        page = None
        while time.time() - started < WEBHOOK_TIMEOUT:
            if page is None:
                page = self.client.get(f"{PSP_WEB}/api/checkout/{transaction}", name="5 ishod").json()["merchantUrl"]
            elif "Čekamo potvrdu" not in self.client.get(page.replace(SHOP_PUBLIC, SHOP), name="6 stranica prodavnice").content.decode():
                self.report(started, None)
                return
            time.sleep(0.2)
        self.report(started, TimeoutError("webhook nije stigao"))

    @staticmethod
    def report(started, error):
        events.request.fire(request_type="ČEKANJE", name="7 webhook posle plaćanja", response_length=0,
                            response_time=(time.time() - started) * 1000, exception=error)


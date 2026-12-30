import os
import random
import string
import time
from urllib.parse import urlsplit

from locust import FastHttpUser, events
from locust.contrib.fasthttp import insecure_ssl_context_factory

PARKING_WEB = os.environ.get("PARKING_WEB", "https://parking.local:5173")
PSP_WEB = os.environ.get("PSP_WEB", "https://psp.local:5174")
BANK_WEB = os.environ.get("BANK_WEB", "https://bank.local:5175")
ZONE_CODE = "GARAZA_SPENS"
PASSWORD = "LocustTest2026"
RESULT_TIMEOUT = 300
TLS_CONTEXT = insecure_ssl_context_factory()

RUN_PREFIX = "".join(random.choices("ABCDEFGHIJKLMNOPRSTUVZ", k=2))
RUN_SUFFIX = "".join(random.choices("ABCDEFGHIJKLMNOPRSTUVZ", k=2))


def card_from_env():
    pan, holder, expiry, cvv = os.environ["TEST_CARD"].split("|")
    return {"pan": pan, "cardholderName": holder, "expiry": expiry, "cvv": cvv}


class ParkingBuyer(FastHttpUser):
    abstract = True
    host = PARKING_WEB
    connection_timeout = 120
    network_timeout = 120
    ssl_context_factory = staticmethod(lambda: TLS_CONTEXT)

    def prepare(self, number):
        self.card = card_from_env()
        self.plate = f"{RUN_PREFIX}{number:05d}{RUN_SUFFIX}"
        account = {"email": f"kupac{number}@locust.test", "password": PASSWORD}
        for _ in range(5):
            if self.sign_in(number, account):
                return True
            time.sleep(random.uniform(1, 3))
        return False

    def sign_in(self, number, account):
        self.refresh_csrf()
        self.post_parking("/api/auth/register", {**account, "fullName": f"Kupac {number}"},
                          "0 priprema: registracija", expected=(201, 409))
        if self.post_parking("/api/auth/login", account, "0 priprema: prijava").status_code != 200:
            return False
        self.refresh_csrf()
        zones = self.client.get("/api/zones", name="0 priprema: zone")
        if zones.status_code != 200:
            return False
        self.zone = next(z for z in zones.json() if z["code"] == ZONE_CODE)
        return True

    def buy(self):
        self.refresh_csrf()
        order = self.post_parking("/api/orders", {
            "plate": self.plate, "zoneId": self.zone["id"], "units": 1,
            "displayedAmount": self.zone["regularUnitPrice"], "currency": self.zone["currency"],
        }, "1 nalog i inicijalizacija", expected=(201,))
        if order.status_code != 201:
            return "GREŠKA: nalog nije napravljen"
        order = order.json()
        transaction = order["checkoutUrl"].rsplit("/", 1)[1]

        chosen = self.post_with_retry(f"{PSP_WEB}/api/checkout/{transaction}/method", {"code": "CARD"},
                                      "2 izbor kartice")
        if chosen.status_code != 200:
            return "GREŠKA: izbor kartice"
        payment = chosen.json()["redirectUrl"].rsplit("/", 1)[1]

        paid = self.post_with_retry(f"{BANK_WEB}/api/pay/{payment}", self.card, "3 plaćanje u banci")
        if paid.status_code != 200:
            return "GREŠKA: plaćanje u banci"
        return self.wait_for_result(order["orderId"])

    def wait_for_result(self, order_id):
        started = time.time()
        while True:
            last_check = time.time() - started > RESULT_TIMEOUT
            response = self.client.get(f"/api/orders/{order_id}", name="4 stanje naloga")
            if response.status_code == 200:
                order = response.json()
                if order["status"] != "PENDING":
                    self.report(started, None)
                    return order["status"] if order["status"] == "PAID" else order["failureReason"]
            if last_check:
                break
            time.sleep(random.uniform(2, 3))
        self.report(started, TimeoutError("potvrda nije stigla"))
        return "GREŠKA: potvrda nije stigla"

    def post_with_retry(self, url, body, name):
        for attempt in range(3):
            response = self.client.post(url, json=body, name=name)
            if response.status_code not in (0, 502, 503, 504):
                break
            time.sleep(1 + attempt)
        return response

    def refresh_csrf(self):
        self.client.get("/api/auth/csrf", name="0 priprema: csrf")

    def post_parking(self, path, body, name, expected=(200,)):
        token = next((c.value for c in self.client.cookiejar
                      if c.name == "XSRF-TOKEN" and c.value
                      and c.domain.lstrip(".").startswith(urlsplit(PARKING_WEB).hostname)), "")
        with self.client.post(path, json=body, headers={"X-XSRF-TOKEN": token}, name=name,
                              catch_response=True) as response:
            if response.status_code in expected:
                response.success()
            else:
                response.failure(f"HTTP {response.status_code}: {(response.text or '')[:200]}")
        return response

    @staticmethod
    def report(started, error):
        events.request.fire(request_type="ČEKANJE", name="5 potvrda posle plaćanja", response_length=0,
                            response_time=(time.time() - started) * 1000, exception=error)

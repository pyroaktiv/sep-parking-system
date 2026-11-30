import { createHash, createHmac, randomUUID } from "node:crypto";
import { readFileSync, writeFileSync, existsSync } from "node:fs";
import { request } from "node:https";
import { tmpdir } from "node:os";
import { join } from "node:path";

const PLUGIN = { host: "psp.local", port: 8451 };
const SECRETS = "infra/secrets/bank-plugin";
const LAST = join(tmpdir(), "sep-poslednja-transakcija.json");

const key = Buffer.from(readFileSync(`${SECRETS}/plugin_card_key`, "utf8").trim(), "base64");
const ca = readFileSync(`${SECRETS}/ca_cert`);

const now = () => new Date().toISOString().replace(/\.\d{3}Z$/, "Z");

function call(path, payload) {
  const body = JSON.stringify(payload);
  const ts = now();
  const bodyHash = createHash("sha256").update(body).digest("hex");
  const signature = createHmac("sha256", key).update(`POST\n${path}\n${ts}\n${bodyHash}`).digest("base64");
  return new Promise((resolve, reject) => {
    const req = request(
      {
        ...PLUGIN,
        path,
        method: "POST",
        ca,
        headers: {
          "Content-Type": "application/json",
          "Content-Length": Buffer.byteLength(body),
          "X-Client-Id": "CARD",
          "X-Timestamp": ts,
          "X-Signature": signature,
        },
      },
      (res) => {
        let data = "";
        res.on("data", (c) => (data += c));
        res.on("end", () => resolve({ status: res.statusCode, body: data }));
      },
    );
    req.on("error", reject);
    req.end(body);
  });
}

async function start(amountRsd, minutes) {
  const tx = {
    transactionId: randomUUID(),
    amount: Math.round(Number(amountRsd) * 100),
    currency: "RSD",
    description: "Proba kartice",
    expiresAt: new Date(Date.now() + Number(minutes) * 60_000).toISOString().replace(/\.\d{3}Z$/, "Z"),
    stan: String(Math.floor(Math.random() * 1_000_000)).padStart(6, "0"),
    pspTimestamp: now(),
    externalId: null,
    settings: { bankMerchantId: "BANK-MERCH-0001" },
  };
  const res = await call("/card/payments", tx);
  console.log(`HTTP ${res.status}`);
  console.log(res.body);
  if (res.status === 200) {
    const parsed = JSON.parse(res.body);
    writeFileSync(LAST, JSON.stringify({ ...tx, externalId: parsed.externalId }));
    console.log(`\nOtvori u pregledaču:\n${parsed.redirectUrl}`);
  }
  return { tx, res };
}

async function status(byStan) {
  if (!existsSync(LAST)) {
    console.log("Prvo pokreni: node probaj-placanje.mjs start");
    return;
  }
  const tx = JSON.parse(readFileSync(LAST, "utf8"));
  if (byStan) tx.externalId = null;
  const res = await call("/card/payments/status", tx);
  console.log(`HTTP ${res.status}`);
  console.log(res.body);
}

async function repeat() {
  if (!existsSync(LAST)) {
    console.log("Prvo pokreni: node probaj-placanje.mjs start");
    return;
  }
  const tx = JSON.parse(readFileSync(LAST, "utf8"));
  const res = await call("/card/payments", { ...tx, externalId: null });
  console.log(`HTTP ${res.status}`);
  console.log(res.body);
}

const [cmd = "start", a, b] = process.argv.slice(2);
if (cmd === "start") await start(a ?? "96", b ?? "15");
else if (cmd === "status") await status(false);
else if (cmd === "status-stan") await status(true);
else if (cmd === "ponovi") await repeat();
else console.log("Komande: start [iznos RSD] [minuta] | status | status-stan | ponovi");

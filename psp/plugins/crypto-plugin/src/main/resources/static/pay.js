const SEPOLIA = "0xaa36a7";
const REJECTED_BY_USER = 4001;
const INVALID_PARAMS = -32602;
const POLL_MS = 5000;

const id = new URLSearchParams(location.search).get("id");
const storageKey = `crypto-payment-${id}`;
const el = (name) => document.getElementById(name);

let payment = null;
let busy = false;

const sent = () => localStorage.getItem(storageKey) !== null;
const expired = () => Date.now() >= new Date(payment.payUntil).getTime();

async function api(path = "", method = "GET") {
  const response = await fetch(`/api/payments/${encodeURIComponent(id)}${path}`, { method });
  if (!response.ok) throw new Error(String(response.status));
  payment = await response.json();
  if (payment.returnUrl) location.assign(payment.returnUrl);
}

function formatEth(wei) {
  const digits = wei.padStart(19, "0");
  const fraction = digits.slice(-18).replace(/0+$/, "");
  return `${digits.slice(0, -18)}${fraction ? "," + fraction : ""} ETH`;
}

function formatMoney(minor, currency) {
  const value = new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 2 }).format(minor / 100);
  return `${value} ${currency}`;
}

function show(message, isError = false) {
  el("message").textContent = message;
  el("message").classList.toggle("error", isError);
}

function showDetails() {
  el("description").textContent = payment.description ?? "–";
  el("price").textContent = formatMoney(payment.amount, payment.currency);
  el("eth").textContent = formatEth(payment.wei);
  el("wallet").textContent = payment.walletAddress;
  el("details").hidden = false;
}

function showState() {
  const left = Math.max(0, Math.floor((new Date(payment.payUntil).getTime() - Date.now()) / 1000));
  const pad = (n) => String(n).padStart(2, "0");
  el("countdown").textContent = `preostalo ${pad(Math.floor(left / 60))}:${pad(left % 60)}`;
  el("countdown").hidden = sent();

  el("pay").hidden = sent();
  el("pay").disabled = busy || expired();
  el("cancel").hidden = busy || sent();

  const hash = localStorage.getItem(storageKey);
  el("explorer").hidden = !hash;
  if (hash) el("explorer").href = `https://sepolia.etherscan.io/tx/${hash}`;
}

function showDefaultMessage() {
  if (sent()) show("Čekamo da mreža potvrdi uplatu (3 potvrde, oko minut). Stranicu možete i da zatvorite.");
  else if (expired()) show("Vreme za plaćanje je isteklo.", true);
  else show("Klikom na „Plati” otvara se MetaMask sa popunjenom uplatom. Potrebno je samo da je potvrdite.");
}

async function pay() {
  if (!window.ethereum) {
    show("Za plaćanje je potreban MetaMask dodatak u pregledaču.", true);
    return;
  }
  busy = true;
  showState();
  try {
    const [from] = await ethereum.request({ method: "eth_requestAccounts" });
    await ethereum.request({ method: "wallet_switchEthereumChain", params: [{ chainId: SEPOLIA }] });
    if (sent() || expired()) return showDefaultMessage();

    localStorage.setItem(storageKey, "");
    showDefaultMessage();
    const hash = await ethereum.request({
      method: "eth_sendTransaction",
      params: [{
        from,
        to: payment.walletAddress,
        value: "0x" + BigInt(payment.wei).toString(16),
        data: payment.tag,
        chainId: SEPOLIA,
      }],
    });
    localStorage.setItem(storageKey, hash);
  } catch (e) {
    if (e.code === REJECTED_BY_USER || e.code === INVALID_PARAMS) localStorage.removeItem(storageKey);
    if (sent()) return;
    show(e.code === REJECTED_BY_USER ? "Uplata nije potvrđena u novčaniku." : `MetaMask: ${e.message}`, true);
  } finally {
    busy = false;
    showState();
  }
}

async function cancel() {
  busy = true;
  showState();
  try {
    await api("/cancel", "POST");
  } catch {
    busy = false;
    showState();
    show("Odustajanje trenutno nije moguće. Pokušajte ponovo.", true);
  }
}

async function poll() {
  try {
    await (sent() ? api("/check", "POST") : api());
  } catch {
  }
  setTimeout(poll, POLL_MS);
}

async function start() {
  try {
    await api();
  } catch (e) {
    show(e.message === "503" ? "PSP trenutno nije dostupan. Osvežite stranicu." : "Plaćanje nije pronađeno.", true);
    return;
  }
  if (payment.returnUrl) return;
  showDetails();
  showDefaultMessage();
  showState();
  setInterval(showState, 1000);
  setTimeout(poll, POLL_MS);
}

el("pay").addEventListener("click", pay);
el("cancel").addEventListener("click", cancel);
start();

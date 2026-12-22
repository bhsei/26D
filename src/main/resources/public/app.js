// NewEra POS - screen helpers
// The screens call the system API of the POS (system_interfaces.md §3); the data below is left from the prototype.

var REGISTER = "R03";         // register ID, first part of every transaction ID (AD-05)
var TAX_RATE = 0.21;          // rate returned by the Tax Calculator (fake)
var DEFAULT_TAX_RATE = 0.21;  // local default rate, used when the Tax Calculator is down (BR-02)

// product catalog (product descriptions)
var CATALOG = {
  "1001": { name: "Hammer 500 g", price: 12.90, rentable: false },
  "1002": { name: "Screwdriver set (6 pcs)", price: 18.50, rentable: false },
  "1003": { name: "Wood screws 4x40 (box 200)", price: 6.75, rentable: false },
  "1004": { name: "Measuring tape 5 m", price: 9.90, rentable: false },
  "1005": { name: "Work gloves", price: 4.20, rentable: false },
  "2001": { name: "Electric drill", price: 89.00, rentable: true, fee: 8.00, deposit: 50.00 },
  "2002": { name: "Pressure washer", price: 199.00, rentable: true, fee: 15.00, deposit: 100.00 },
  "2003": { name: "Ladder 3 m", price: 120.00, rentable: true, fee: 6.00, deposit: 40.00 }
};

// rentable items (one physical unit each, with serial number and status)
// heldBy: another register has a hold on the item in the store database (AD-05, UC3 ext. 7b)
var RENTAL_ITEMS = {
  "SN-2001-01": { product: "2001", status: "Available" },
  "SN-2001-02": { product: "2001", status: "Rented" },
  "SN-2002-01": { product: "2002", status: "Available", heldBy: "Register 01" },
  "SN-2002-05": { product: "2002", status: "Rented" },
  "SN-2003-01": { product: "2003", status: "Under maintenance" },
  "SN-2003-02": { product: "2003", status: "Available" },
  "SN-2003-03": { product: "2003", status: "Rented" }
};

var TENDER_NAMES = { cash: "Cash", card: "Credit card", check: "Check" };

function money(n) {
  return n.toFixed(2).replace(".", ",") + " €";
}

function parseAmount(s) {
  return parseFloat(String(s).replace(",", ".")) || 0;
}

function round2(n) {
  return Math.round(n * 100) / 100;
}

// amounts of the API are strings with two decimals ("37.90", system_interfaces.md §2)
function num(s) {
  return s === null || s === undefined ? 0 : parseFloat(s);
}

function apiAmount(n) {
  return round2(n).toFixed(2);
}

// ---------- system API (system_interfaces.md §2, §3) ----------
// api("POST", "/api/sales", body) gives a Promise of the JSON answer (null for 204).
// An answer that is not 2xx rejects with { status, error, message, data }: message is the text for the cashier.
function api(method, path, body) {
  var options = { method: method, headers: {} };
  if (body !== undefined) {
    options.headers["Content-Type"] = "application/json";
    options.body = JSON.stringify(body);
  }
  return fetch(path, options).then(function (response) {
    if (response.status === 204) return null;
    return response.text().then(function (text) {
      var data = null;
      try { data = text ? JSON.parse(text) : null; } catch (e) {}
      if (response.ok) return data;
      throw {
        status: response.status,
        error: data && data.error,
        message: (data && data.message) || "The POS did not answer (" + response.status + ").",
        data: data
      };
    });
  }, function () {
    throw { status: 0, error: "OFFLINE", message: "The POS application does not answer. Check that it is running." };
  });
}

// 409 without an open cashier session: the routes of UC4 log the cashier in first. Only that 409 gets the hint; the
// other 409 (store database not available, item not in the sale...) show their own message.
function noSessionText(e) {
  return e.status === 409 && /no open cashier session/i.test(e.message || "")
    ? "No open cashier session. Log in and enter the opening cash first."
    : e.message;
}

// ---------- values kept between pages (sessionStorage) ----------

function getSetting(key, fallback) {
  try {
    var v = sessionStorage.getItem(key);
    if (v !== null) return v;
  } catch (e) {}
  return fallback;
}

function setSetting(key, value) {
  try {
    sessionStorage.setItem(key, value);
  } catch (e) {}
}

function getList(key) {
  try {
    var raw = sessionStorage.getItem(key);
    if (raw) return JSON.parse(raw);
  } catch (e) {}
  return null;
}

function setList(key, list) {
  setSetting(key, JSON.stringify(list));
}

function flag(key) {
  return getSetting(key, "no") === "yes";
}

function setFlag(key, on) {
  setSetting(key, on ? "yes" : "no");
}

function taxOffline() {
  return flag("tax_offline");
}

// the current transaction, so it survives page changes
function loadTx() {
  return getList("pos_tx");
}

function saveTx(tx) {
  setList("pos_tx", tx);
}

function clearTx() {
  try {
    sessionStorage.removeItem("pos_tx");
  } catch (e) {}
}

// transaction ID = receipt number: register ID, a dash and the counter of the register (AD-05)
function nextTxId() {
  var n = parseInt(getSetting("tx_counter", "153"), 10) + 1;
  setSetting("tx_counter", String(n));
  return REGISTER + "-" + ("000000" + n).slice(-6);
}

// cash of the session, for the expected cash when the session is closed (FR-62)
function recordCash(amount) {
  var cash = parseAmount(getSetting("session_cash", "0")) + amount;
  setSetting("session_cash", String(round2(cash)));
  setSetting("session_count", String(parseInt(getSetting("session_count", "0"), 10) + 1));
}

// subtotal, tax, deposit and total of a transaction
function computeTotals(tx) {
  if (tx.totals) {
    // calculated by the POS at endSale or endRental (Tax Calculator or default rate); the deposit is not taxed
    return { subtotal: tx.totals.subtotal, tax: tx.totals.tax, deposit: tx.totals.deposit || 0, total: tx.totals.total };
  }
  if (tx.amountDue) {
    // rental return: rest of the late fee and its tax, already calculated (FR-73)
    return { subtotal: tx.amountDue, tax: 0, deposit: 0, total: tx.amountDue };
  }
  var subtotal = 0;
  tx.lines.forEach(function (l) {
    subtotal += l.price * l.qty;
  });
  var rate = taxOffline() ? DEFAULT_TAX_RATE : TAX_RATE;
  var tax = round2(subtotal * rate);
  var deposit = tx.deposit || 0;
  return {
    subtotal: subtotal,
    tax: tax,
    deposit: deposit,
    total: subtotal + tax + deposit
  };
}

// an amount typed by the cashier: digits with at most two decimals, "150,00" or "150.00" (FR-47, FR-61)
function validAmount(s) {
  return /^\d+([.,]\d{1,2})?$/.test(s);
}

// date and time of the API (UTC) in the time of the register
function dateTime(iso) {
  return iso ? new Date(iso).toLocaleString("en-GB", { dateStyle: "short", timeStyle: "short" }) : "";
}

// text of the POS or of a file shown inside HTML
function esc(s) {
  return String(s === null || s === undefined ? "" : s).replace(/[&<>"']/g, function (c) { return "&#" + c.charCodeAt(0) + ";"; });
}

function showMsg(id, kind, text) {
  var el = document.getElementById(id);
  el.className = "msg msg-" + kind;
  el.textContent = text;
}

// shows the cashier name, register and clock in the top bar
function fillTopbar() {
  var register = document.getElementById("register");
  if (register && getSetting("register", "")) register.textContent = "Register " + getSetting("register", "");

  var el = document.getElementById("cashier");
  if (el) el.textContent = "Cashier: " + (getSetting("cashier", "") || "-");

  var clock = document.getElementById("clock");
  if (clock) {
    var tick = function () {
      var d = new Date();
      clock.textContent = d.toLocaleDateString("en-GB") + "  " +
        d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" });
    };
    tick();
    setInterval(tick, 30000);
  }
}

document.addEventListener("DOMContentLoaded", fillTopbar);

// ---------- pending refund mode of S-07 and S-09 (system_interfaces.md §3.8) ----------
// The ID of a saved return or rental return opened from the pending refunds of S-02 (?refund=ID), or "" when the
// screen is opened to make a new one.
function pendingRefundID() {
  var id = new URLSearchParams(window.location.search).get("refund");
  return id ? id.trim().toUpperCase() : "";
}

// A refund refused by the Payment Service is NEEDS_APPROVAL, so GET /api/refunds?status=PENDING does not list it any
// more: S-02 keeps it in this list until a store manager approves the cash (9b2a).
function keepToApprove(kind, id, amount, keep) {
  var list = (getList("refunds_to_approve") || []).filter(function (x) { return x.id !== id; });
  if (keep) list.push({ id: id, kind: kind, amount: amount, needsApproval: true });
  setList("refunds_to_approve", list);
}

// Shows the saved refund in place of the screen and sends only GET …/refund, then POST …/refund-status while it is
// PENDING, and POST …/cash-approval with D-01 when it is NEEDS_APPROVAL. No new return is created.
// opts: { kind: "RETURN" or "RENTAL_RETURN", path: "/api/returns/" or "/api/rental-returns/", id, text }
function openPendingRefund(opts) {
  var base = opts.path + encodeURIComponent(opts.id);
  var refund = null;
  var main = document.querySelector(".main");
  main.innerHTML =
    "<div class='left'><div class='panel'>" +
      "<h2>Pending refund · " + esc(opts.text) + " " + esc(opts.id) + "</h2>" +
      "<div class='status-list' style='font-size:16px'>" +
        "<div><span>State</span><strong id='p-state'>-</strong></div>" +
        "<div><span>Amount</span><strong id='p-amount'>-</strong></div>" +
        "<div><span>Tender</span><strong id='p-tender'>-</strong></div>" +
      "</div>" +
      "<div id='p-msg' class='msg hidden' style='margin-top:12px'></div>" +
    "</div></div>" +
    "<div class='right'>" +
      "<button id='p-check' class='btn btn-big hidden'>Check status</button>" +
      "<button id='p-cash' class='btn btn-primary btn-big hidden'>Pay in cash (manager)</button>" +
      "<div style='flex:1'></div>" +
      "<a class='btn btn-big' href='menu.html'>Back to menu</a>" +
    "</div>";
  var STATES = { PENDING: "Pending (card)", NEEDS_APPROVAL: "Refused, needs approval", CARD_REFUNDED: "Refunded to the card",
                 CASH_PAID: "Paid in cash" };
  var TENDERS = { CASH: "Cash", CREDIT_CARD: "Credit card", CHECK: "Check" };

  function draw(state) {
    refund.refund = state;
    document.getElementById("p-state").textContent = STATES[state] || state;
    document.getElementById("p-amount").textContent = money(num(refund.amount));
    document.getElementById("p-tender").textContent = TENDERS[refund.tender] || refund.tender;
    document.getElementById("p-check").classList.toggle("hidden", state !== "PENDING");
    document.getElementById("p-cash").classList.toggle("hidden", state !== "NEEDS_APPROVAL");
    keepToApprove(opts.kind, opts.id, refund.amount, state === "NEEDS_APPROVAL");
  }

  // checkRefundStatus (9b2b): asks the Payment Service again with the same transaction ID
  function check() {
    showMsg("p-msg", "info", "Asking the Payment Service...");   // NFR-18
    api("POST", base + "/refund-status").then(function (r) {
      draw(r.refund);
      if (r.refund === "PENDING") showMsg("p-msg", "warn", "The refund is still pending. Do not pay cash.");
      else if (r.refund === "NEEDS_APPROVAL") showMsg("p-msg", "warn", "The card refund was refused. A store manager can approve it in cash.");
      else showMsg("p-msg", "ok", "The refund to the card is confirmed.");
    }, function (e) { showMsg("p-msg", "error", noSessionText(e)); });
  }

  // approveCashRefund (Contract 9) with D-01; the receipt was printed at the confirmation (reprintReceipt for a copy)
  function approve(error) {
    managerApproval({ title: "Approve cash refund", text: "Refund " + money(num(refund.amount)) + " in cash (card refund refused).",
                      reason: true, error: error }, function (m) {
      api("POST", base + "/cash-approval", { reason: m.reason, manager: { employeeID: m.id, pin: m.pin } }).then(function (r) {
        draw("CASH_PAID");
        recordCash(-num(refund.amount));
        showMsg("p-msg", r.drawerStatus === "ERROR" ? "warn" : "ok", "Pay " + money(num(refund.amount)) + " in cash, approved by " +
          m.id + "." + (r.drawerStatus === "ERROR" ? " The cash drawer did not open: open it with the key." : ""));
      }, function (e) {
        if (e.status === 403) approve("Not approved: " + m.id + " is not an active store manager, or the PIN is wrong.");
        else showMsg("p-msg", "error", noSessionText(e));
      });
    });
  }

  document.getElementById("p-check").addEventListener("click", check);
  document.getElementById("p-cash").addEventListener("click", function () { approve(); });

  api("GET", base + "/refund").then(function (r) {
    refund = r;
    draw(r.refund);
    if (r.refund === "PENDING") check();
    else if (r.refund !== "NEEDS_APPROVAL") showMsg("p-msg", "ok", "This refund is done; nothing is left to do.");
  }, function (e) {
    if (e.status === 404) keepToApprove(opts.kind, opts.id, null, false);
    showMsg("p-msg", "error", e.status === 404 ? "No saved refund for " + opts.id + "." : noSessionText(e));
  });
}

// ---------- D-01 manager approval (dialog) ----------
// Asks for the employee ID and the PIN of a store manager and, when needed, a reason.
// opts: { title, text, reason: true/false, extra: "label of an extra field" }
// onOk({ id, pin, reason, extra }) is called when the fields are filled; opts.onCancel when the dialog is cancelled.
// The POS checks the store manager and the PIN (HR System or local list); the PIN goes only in the request (NFR-08).
// opts.error: a message to show when the dialog opens again.
function managerApproval(opts, onOk) {
  closeOverlay();

  var overlay = document.createElement("div");
  overlay.id = "overlay";
  overlay.className = "scan-overlay";
  overlay.innerHTML =
    "<div class='scan-box'>" +
      "<h2>" + opts.title + "</h2>" +
      (opts.text ? "<p>" + opts.text + "</p>" : "") +
      "<div id='d-error' class='msg msg-error hidden'></div>" +
      (opts.extra ? "<div class='field'><label for='d-extra'>" + opts.extra + "</label><input id='d-extra' type='text'></div>" : "") +
      "<div class='row'>" +
        "<div class='field'><label for='d-id'>Store manager ID</label><input id='d-id' type='text' placeholder='E-200'></div>" +
        "<div class='field'><label for='d-pin'>PIN</label><input id='d-pin' type='password'></div>" +
      "</div>" +
      (opts.reason ? "<div class='field'><label for='d-reason'>Reason</label><input id='d-reason' type='text'></div>" : "") +
      "<div class='btn-group'>" +
        "<button class='btn btn-primary' id='d-ok'>Approve</button>" +
        "<button class='btn' id='d-cancel'>Cancel</button>" +
      "</div>" +
    "</div>";
  document.body.appendChild(overlay);
  document.getElementById(opts.extra ? "d-extra" : "d-id").focus();

  if (opts.error) {
    document.getElementById("d-error").textContent = opts.error;
    document.getElementById("d-error").classList.remove("hidden");
  }

  document.getElementById("d-cancel").addEventListener("click", function () {
    closeOverlay();
    if (opts.onCancel) opts.onCancel();
  });
  document.getElementById("d-ok").addEventListener("click", function () {
    var id = document.getElementById("d-id").value.trim().toUpperCase();
    var pin = document.getElementById("d-pin").value;
    var reason = opts.reason ? document.getElementById("d-reason").value.trim() : "";
    var extra = opts.extra ? document.getElementById("d-extra").value.trim() : "";
    var err = document.getElementById("d-error");
    var problem = "";
    if (opts.extra && extra === "") problem = "Enter the " + opts.extra.toLowerCase() + ".";
    else if (id === "") problem = "Enter the ID of the store manager.";
    else if (pin === "") problem = "Enter the PIN of the store manager.";
    else if (opts.reason && reason === "") problem = "Enter the reason.";
    if (problem) {
      err.textContent = problem;
      err.classList.remove("hidden");
      return;
    }
    closeOverlay();
    onOk({ id: id, pin: pin, reason: reason, extra: extra });
  });
}

function closeOverlay() {
  var el = document.getElementById("overlay");
  if (el) el.parentNode.removeChild(el);
}

// ---------- barcode scanner (simulated) ----------
// Opens a scanner window. The prototype has no real camera: the cashier
// clicks one of the example barcodes to "scan" it.
// codes: [{ code: "1001", label: "Hammer 500 g" }, ...]
// onScan(code) is called with the scanned code.
function openScanner(title, codes, onScan) {
  closeScanner();

  var overlay = document.createElement("div");
  overlay.id = "scanner";
  overlay.className = "scan-overlay";

  var list = codes.map(function (c) {
    return "<button class='scan-code' data-code='" + c.code + "'>" +
      "<span class='bars'></span><strong>" + c.code + "</strong>" +
      (c.label ? "<small>" + c.label + "</small>" : "") + "</button>";
  }).join("");

  overlay.innerHTML =
    "<div class='scan-box'>" +
      "<h2>" + title + "</h2>" +
      "<div class='scan-view'><div class='scan-frame'><div class='scan-laser'></div></div>" +
        "<p id='scan-status'>Hold the barcode in front of the scanner</p></div>" +
      "<p class='scan-hint'>Prototype: click a barcode to simulate a scan.</p>" +
      "<div class='scan-codes'>" + list + "</div>" +
      "<button class='btn' id='scan-close'>Close</button>" +
    "</div>";

  document.body.appendChild(overlay);

  overlay.querySelectorAll(".scan-code").forEach(function (b) {
    b.addEventListener("click", function () {
      var code = b.getAttribute("data-code");
      document.getElementById("scan-status").textContent = "Scanned: " + code;
      overlay.querySelector(".scan-view").classList.add("scan-ok");
      beep();
      setTimeout(function () {
        closeScanner();
        onScan(code);
      }, 500);
    });
  });
  document.getElementById("scan-close").addEventListener("click", closeScanner);
  overlay.addEventListener("click", function (e) {
    if (e.target === overlay) closeScanner();
  });
}

function closeScanner() {
  var el = document.getElementById("scanner");
  if (el) el.parentNode.removeChild(el);
}

document.addEventListener("keydown", function (e) {
  if (e.key === "Escape") {
    closeScanner();
    var cancel = document.getElementById("d-cancel");
    if (cancel) cancel.click();
  }
});

// short beep, like a real scanner
function beep() {
  try {
    var ctx = new (window.AudioContext || window.webkitAudioContext)();
    var osc = ctx.createOscillator();
    var gain = ctx.createGain();
    osc.frequency.value = 1800;
    gain.gain.value = 0.1;
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.12);
  } catch (e) {}
}

import fs from 'fs/promises';
import path from 'path';
import express from 'express';
import qrcode from 'qrcode';
import pino from 'pino';
import { GesendeteNachrichten } from './gesendete-nachrichten.js';
import makeWASocket, {
  useMultiFileAuthState,
  DisconnectReason,
  fetchLatestBaileysVersion,
  fetchLatestWaWebVersion,
  proto
} from '@whiskeysockets/baileys';

const port = Number(process.env.PTM_WA_PORT || 9215);
const sessionDir = process.env.PTM_WA_SESSION_DIR || '.ptm-wa-session';
// Fingerabdruck der Bridge-Dateien, von PTM beim Start gesetzt; PTM erkennt daran eine veraltete laufende Bridge.
const stempel = process.env.PTM_WA_BRIDGE_STAMP || '';

const VERSIONS_ABFRAGE_TIMEOUT_MS = 5000;
const ERSTE_WARTEZEIT_MS = 2000;
const MAX_WARTEZEIT_MS = 60000;
// WhatsApp lehnt mit 405 eine veraltete Client-Version ab (Issue #45). Nach so vielen Versuchen in Folge geben wir auf.
const MAX_ABGELEHNT_VERSUCHE = 3;
const CODE_ABGELEHNT = 405;

// Gesendete Nachrichten für Nachfragen der Empfänger („Es wird auf diese Nachricht gewartet“).
const gesendet = new GesendeteNachrichten(path.join(sessionDir, 'ptm-gesendet.json'), {
  max: 300,
  ttlMs: 7 * 24 * 60 * 60 * 1000,
  verzoegerungMs: 1000,
  kodiere: (nachricht) => proto.Message.encode(nachricht).finish(),
  dekodiere: (daten) => proto.Message.decode(daten)
});

// Warnungen und Fehler von Baileys landen auf stdout und damit im PTM-Log (DEBUG).
const baileysLogger = pino({ level: 'warn' });

let lastQr = '';
let status = 'starting';
let sock = null;
let waVersion = null;
let fehlversuche = 0;
let abgelehntVersuche = 0;
let neuverbindenTimer = null;

function mitTimeout(promise, ms) {
  let timer;
  const ablauf = new Promise((_resolve, reject) => {
    timer = setTimeout(() => reject(new Error(`Timeout nach ${ms} ms`)), ms);
  });
  return Promise.race([promise, ablauf]).finally(() => clearTimeout(timer));
}

/**
 * Ermittelt die aktuelle WhatsApp-Web-Version. Die in Baileys eingebaute Version veraltet und wird von WhatsApp
 * irgendwann mit 405 abgelehnt. Reihenfolge: Baileys-Repository, WhatsApp Web, eingebaute Version (undefined).
 */
async function ermittleWaVersion() {
  const quellen = [
    ['Baileys', fetchLatestBaileysVersion],
    ['WhatsApp Web', fetchLatestWaWebVersion]
  ];
  for (const [name, abfrage] of quellen) {
    try {
      const ergebnis = await mitTimeout(abfrage({}), VERSIONS_ABFRAGE_TIMEOUT_MS);
      if (ergebnis && Array.isArray(ergebnis.version) && !ergebnis.error) {
        console.log(`WhatsApp-Version aus ${name}: ${ergebnis.version.join('.')}`);
        return ergebnis.version;
      }
      console.log(`WhatsApp-Version aus ${name} nicht verfügbar: ${ergebnis && ergebnis.error}`);
    } catch (error) {
      console.log(`WhatsApp-Version aus ${name} nicht abrufbar: ${error.message}`);
    }
  }
  console.log('Verwende die in Baileys eingebaute WhatsApp-Version');
  return undefined;
}

async function starteVerbindung() {
  neuverbindenTimer = null;
  if (waVersion === null) {
    waVersion = await ermittleWaVersion();
  }
  const { state, saveCreds } = await useMultiFileAuthState(sessionDir);
  sock = makeWASocket({
    auth: state,
    version: waVersion,
    logger: baileysLogger,
    getMessage: gesendeteNachricht
  });

  sock.ev.on('creds.update', saveCreds);

  sock.ev.on('connection.update', (update) => {
    if (update.qr) {
      lastQr = update.qr;
      status = 'qr';
    }
    if (update.connection === 'open') {
      lastQr = '';
      status = 'ready';
      fehlversuche = 0;
      abgelehntVersuche = 0;
    }
    if (update.connection === 'close') {
      verbindungGeschlossen(statusCodeAus(update));
    }
  });
}

function statusCodeAus(update) {
  const fehler = update.lastDisconnect && update.lastDisconnect.error;
  return fehler && fehler.output ? fehler.output.statusCode : 0;
}

function verbindungGeschlossen(code) {
  lastQr = '';
  if (code === DisconnectReason.loggedOut) {
    status = 'disconnected:logged_out';
    return;
  }
  status = `disconnected:${code}`;
  if (code === CODE_ABGELEHNT) {
    abgelehntVersuche += 1;
    if (abgelehntVersuche >= MAX_ABGELEHNT_VERSUCHE) {
      console.log(`WhatsApp lehnt die Verbindung ab (${code}), keine weiteren Versuche`);
      return;
    }
    // Vor dem nächsten Versuch die WhatsApp-Version neu ermitteln.
    waVersion = null;
  }
  if (code === DisconnectReason.restartRequired) {
    // Normal direkt nach dem QR-Scan: sofort neu verbinden.
    planeNeuverbindung(0);
    return;
  }
  fehlversuche += 1;
  planeNeuverbindung(Math.min(ERSTE_WARTEZEIT_MS * 2 ** (fehlversuche - 1), MAX_WARTEZEIT_MS));
}

function planeNeuverbindung(wartezeitMs) {
  if (neuverbindenTimer) {
    return;
  }
  neuverbindenTimer = setTimeout(() => {
    starteVerbindung().catch((error) => {
      status = `error:${error.message}`;
    });
  }, wartezeitMs);
}

async function gesendeteNachricht(key) {
  const nachricht = gesendet.finde(key && key.id);
  console.log(nachricht
    ? `Nachricht ${key.id} für einen Empfänger erneut bereitgestellt`
    : `Nachfrage zu unbekannter Nachricht ${key && key.id}`);
  return nachricht;
}

gesendet.laden()
  .then(() => starteVerbindung())
  .catch((error) => {
    status = `error:${error.message}`;
  });

const app = express();
app.use(express.json({ limit: '25mb' }));

app.get('/status', (_req, res) => {
  res.json({ status, qr: lastQr, stamp: stempel });
});

app.post('/shutdown', (_req, res) => {
  res.json({ ok: true });
  console.log('Beende WhatsApp-Bridge auf Anforderung von PTM');
  setTimeout(() => {
    if (sock) {
      sock.end(undefined);
    }
    process.exit(0);
  }, 100);
});

app.get('/qr', async (_req, res) => {
  res.type('html').send(await qrSeite());
});

app.get('/groups', async (_req, res) => {
  if (status !== 'ready') {
    res.status(409).json({ error: 'WhatsApp is not ready', status });
    return;
  }
  try {
    const gruppen = await sock.groupFetchAllParticipating();
    res.json({
      chats: Object.entries(gruppen).map(([id, meta]) => ({ id, name: meta.subject || id, type: 'Gruppe' }))
    });
  } catch (error) {
    res.status(502).json({ error: error.message });
  }
});

app.post('/logout', async (_req, res) => {
  try {
    if (sock) {
      await sock.logout();
    }
  } catch (error) {
    // Konto ist serverseitig ggf. schon getrennt - trotzdem lokale Session entfernen.
  }
  gesendet.leeren();
  try {
    await fs.rm(sessionDir, { recursive: true, force: true });
  } catch (error) {
    res.status(500).json({ error: error.message });
    return;
  }
  status = 'disconnected:logged_out';
  lastQr = '';
  res.json({ ok: true });
});

app.post('/send-image', async (req, res) => {
  if (status !== 'ready') {
    res.status(409).json({ error: 'WhatsApp is not ready', status });
    return;
  }
  const { chatId, caption, imageBase64 } = req.body || {};
  if (!chatId || !imageBase64) {
    res.status(400).json({ error: 'chatId and imageBase64 are required' });
    return;
  }
  try {
    gesendet.merke(await sock.sendMessage(chatId, { image: Buffer.from(imageBase64, 'base64'), caption: caption || '' }));
    res.json({ ok: true });
  } catch (error) {
    res.status(502).json({ error: error.message });
  }
});

app.post('/send-text', async (req, res) => {
  if (status !== 'ready') {
    res.status(409).json({ error: 'WhatsApp is not ready', status });
    return;
  }
  const { chatId, text } = req.body || {};
  if (!chatId || !text) {
    res.status(400).json({ error: 'chatId and text are required' });
    return;
  }
  try {
    gesendet.merke(await sock.sendMessage(chatId, { text: String(text) }));
    res.json({ ok: true });
  } catch (error) {
    res.status(502).json({ error: error.message });
  }
});

app.listen(port, '127.0.0.1', () => {
  console.log(`PTM WhatsApp bridge listening on http://127.0.0.1:${port}`);
});

function escapeHtml(value) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;');
}

async function qrSeite() {
  let refreshSekunden = null;
  let inhalt;

  if (status === 'ready') {
    inhalt = `
      <div class="badge">&#10003;</div>
      <h1>WhatsApp verbunden</h1>
      <p class="sub">PétTurnMngr kann jetzt Bilder in die konfigurierten Chats posten. Diese Seite kann geschlossen werden.</p>`;
  } else if (status === 'disconnected:logged_out') {
    refreshSekunden = null;
    inhalt = `
      <h1 class="fehler">Abgemeldet</h1>
      <p class="sub">Das Gerät wurde in WhatsApp getrennt. Bitte in den PétTurnMngr-Optionen (Extras &gt; Optionen &gt;
      PétTurnMngr &gt; WhatsApp-Chats) erneut auf „Login / QR-Code“ klicken, um einen neuen Code zu erhalten.</p>`;
  } else if (typeof status === 'string' && status.startsWith('error:')) {
    refreshSekunden = 5;
    inhalt = `
      <h1 class="fehler">Fehler</h1>
      <p class="sub">${escapeHtml(status)}</p>`;
  } else if (lastQr) {
    refreshSekunden = 15;
    const dataUrl = await qrcode.toDataURL(lastQr);
    inhalt = `
      <h1>WhatsApp-Anmeldung</h1>
      <p class="sub">Scanne diesen QR-Code mit deinem Handy, um PétTurnMngr mit WhatsApp zu verbinden.</p>
      <ol>
        <li>WhatsApp auf dem Handy öffnen</li>
        <li>Einstellungen &rarr; <strong>Verknüpfte Geräte</strong> öffnen
          (Android: die drei Punkte oben rechts &rarr; <strong>Verknüpfte Geräte</strong>)</li>
        <li><strong>Gerät verknüpfen</strong> antippen</li>
        <li>Diesen QR-Code mit der Handykamera im WhatsApp-Scanner erfassen</li>
      </ol>
      <img class="qr" alt="WhatsApp QR-Code" src="${dataUrl}">
      <p class="status">Der Code wird alle 15 Sekunden automatisch aktualisiert.</p>`;
  } else {
    refreshSekunden = 3;
    inhalt = `
      <h1>WhatsApp-Bridge wird vorbereitet&hellip;</h1>
      <p class="sub">Der QR-Code erscheint hier automatisch, sobald er bereit ist.</p>`;
  }

  const refreshTag = refreshSekunden ? `<meta http-equiv="refresh" content="${refreshSekunden}">` : '';

  return `<!doctype html>
<html lang="de">
<head>
<meta charset="utf-8">
${refreshTag}
<title>PétTurnMngr &ndash; WhatsApp-Anmeldung</title>
<style>
  body { font-family: -apple-system, "Segoe UI", Roboto, sans-serif; background:#F3F4F6; color:#1F2937;
         margin:0; padding:32px 16px; display:flex; justify-content:center; }
  .karte { background:#fff; border-radius:12px; box-shadow:0 1px 4px rgba(0,0,0,.12); max-width:420px;
           width:100%; padding:28px 32px; text-align:center; box-sizing:border-box; }
  h1 { font-size:20px; margin:0 0 8px; }
  .sub { color:#6B7280; font-size:13px; margin:0 0 18px; line-height:1.5; }
  ol { text-align:left; font-size:14px; line-height:1.7; padding-left:22px; margin:0 0 20px; }
  img.qr { width:260px; height:260px; border:1px solid #E5E7EB; border-radius:8px; padding:8px; }
  .status { margin-top:16px; font-size:12px; color:#9CA3AF; }
  .fehler { color:#DC2626; }
  .badge { display:inline-flex; align-items:center; justify-content:center; width:48px; height:48px;
           border-radius:50%; background:#16A34A; color:#fff; font-size:26px; margin-bottom:12px; }
</style>
</head>
<body>
  <div class="karte">${inhalt}</div>
</body>
</html>`;
}

import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'fs/promises';
import os from 'os';
import path from 'path';

import { GesendeteNachrichten } from './gesendete-nachrichten.js';

const kodiere = (nachricht) => Buffer.from(JSON.stringify(nachricht));
const dekodiere = (daten) => JSON.parse(Buffer.from(daten).toString());

async function speicher(optionen = {}) {
  const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'ptm-gesendet-'));
  return new GesendeteNachrichten(path.join(dir, 'ptm-gesendet.json'), {
    max: 3, ttlMs: 1000, verzoegerungMs: 0, kodiere, dekodiere, ...optionen
  });
}

const nachricht = (id, text) => ({ key: { id }, message: { conversation: text } });
const warte = (ms) => new Promise((ok) => setTimeout(ok, ms));

test('findet gemerkte Nachricht', async () => {
  const s = await speicher();
  s.merke(nachricht('A', 'Rangliste'));
  assert.deepEqual(s.finde('A'), { conversation: 'Rangliste' });
  assert.equal(s.finde('X'), undefined);
  assert.equal(s.finde(undefined), undefined);
  s.leeren();
});

test('ignoriert unvollständige Rückgaben', async () => {
  const s = await speicher();
  s.merke(undefined);
  s.merke({ key: {} , message: {} });
  s.merke({ key: { id: 'A' } });
  assert.equal(s.anzahl, 0);
});

test('hält höchstens max Nachrichten, älteste fliegen zuerst', async () => {
  const s = await speicher();
  for (const id of ['A', 'B', 'C', 'D']) {
    s.merke(nachricht(id, id));
  }
  assert.equal(s.anzahl, 3);
  assert.equal(s.finde('A'), undefined);
  assert.deepEqual(s.finde('D'), { conversation: 'D' });
  s.leeren();
});

test('abgelaufene Nachrichten werden nicht mehr geliefert', async () => {
  let zeit = 0;
  const s = await speicher({ jetzt: () => zeit });
  s.merke(nachricht('A', 'alt'));
  zeit = 2000;
  assert.equal(s.finde('A'), undefined);
  s.leeren();
});

test('überlebt einen Neustart über die Datei', async () => {
  const s = await speicher();
  s.merke(nachricht('A', 'Spielrunde 3'));
  await warte(50);
  const neu = new GesendeteNachrichten(s.datei, { max: 3, ttlMs: 1000, verzoegerungMs: 0, kodiere, dekodiere });
  await neu.laden();
  assert.deepEqual(neu.finde('A'), { conversation: 'Spielrunde 3' });
});

test('fehlende oder kaputte Datei ergibt leeren Speicher', async () => {
  const s = await speicher();
  await s.laden();
  assert.equal(s.anzahl, 0);
  await fs.writeFile(s.datei, 'kein json');
  await s.laden();
  assert.equal(s.anzahl, 0);
});

test('leeren verhindert verspätetes Schreiben', async () => {
  const s = await speicher({ verzoegerungMs: 30 });
  s.merke(nachricht('A', 'x'));
  s.leeren();
  await warte(60);
  await assert.rejects(fs.access(s.datei));
});

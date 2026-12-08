import fs from 'fs/promises';

/**
 * Merkt sich gesendete Nachrichten, damit die Bridge Nachfragen der Empfänger beantworten kann („Es wird auf diese
 * Nachricht gewartet“): Kann ein Handy eine Nachricht nicht entschlüsseln, fordert es sie beim Absender erneut an.
 * Baileys hält gesendete Nachrichten dafür nur 5 Minuten und nur bis zur nächsten Neuverbindung vor; dieser Speicher
 * überlebt beides und – über eine Datei – auch einen Neustart der Bridge.
 *
 * Gespeichert wird nur der Nachrichteninhalt (bei Bildern der Verweis auf den verschlüsselten Upload, keine Bilddaten).
 */
export class GesendeteNachrichten {
  /**
   * @param {string} datei Speicherort (JSON)
   * @param {object} optionen max = höchstens so viele Nachrichten, ttlMs = so lange gültig,
   *   verzoegerungMs = Schreiben gebündelt nach dieser Zeit, kodiere/dekodiere = proto.Message ↔ Uint8Array
   */
  constructor(datei, { max, ttlMs, verzoegerungMs, kodiere, dekodiere, jetzt = Date.now }) {
    this.datei = datei;
    this.max = max;
    this.ttlMs = ttlMs;
    this.verzoegerungMs = verzoegerungMs;
    this.kodiere = kodiere;
    this.dekodiere = dekodiere;
    this.jetzt = jetzt;
    /** Nachrichten-ID → { zeit, daten (base64) }, älteste zuerst. */
    this.eintraege = new Map();
    this.speicherTimer = null;
  }

  async laden() {
    try {
      const gelesen = JSON.parse(await fs.readFile(this.datei, 'utf8'));
      const grenze = this.jetzt() - this.ttlMs;
      for (const [id, eintrag] of gelesen) {
        if (eintrag && eintrag.zeit >= grenze && typeof eintrag.daten === 'string') {
          this.eintraege.set(id, eintrag);
        }
      }
      this.kuerzen();
    } catch (error) {
      if (error.code !== 'ENOENT') {
        console.log(`Gesendete Nachrichten nicht lesbar, beginne leer: ${error.message}`);
      }
    }
  }

  /** @param nachricht Rückgabe von sock.sendMessage (mit key.id und message) */
  merke(nachricht) {
    if (!nachricht || !nachricht.key || !nachricht.key.id || !nachricht.message) {
      return;
    }
    const daten = Buffer.from(this.kodiere(nachricht.message)).toString('base64');
    this.eintraege.delete(nachricht.key.id);
    this.eintraege.set(nachricht.key.id, { zeit: this.jetzt(), daten });
    this.kuerzen();
    this.planeSpeichern();
  }

  /** @returns die Nachricht zur ID oder undefined */
  finde(id) {
    const eintrag = id ? this.eintraege.get(id) : undefined;
    if (!eintrag || eintrag.zeit < this.jetzt() - this.ttlMs) {
      return undefined;
    }
    return this.dekodiere(Buffer.from(eintrag.daten, 'base64'));
  }

  /** Vergisst alles, z.B. nach dem Abmelden (die Datei liegt im gelöschten Sitzungsordner). */
  leeren() {
    this.eintraege.clear();
    if (this.speicherTimer) {
      clearTimeout(this.speicherTimer);
      this.speicherTimer = null;
    }
  }

  get anzahl() {
    return this.eintraege.size;
  }

  kuerzen() {
    const grenze = this.jetzt() - this.ttlMs;
    for (const [id, eintrag] of this.eintraege) {
      if (this.eintraege.size <= this.max && eintrag.zeit >= grenze) {
        break;
      }
      this.eintraege.delete(id);
    }
  }

  planeSpeichern() {
    if (this.speicherTimer) {
      return;
    }
    this.speicherTimer = setTimeout(() => {
      this.speicherTimer = null;
      this.speichern().catch((error) => console.log(`Gesendete Nachrichten nicht speicherbar: ${error.message}`));
    }, this.verzoegerungMs);
  }

  async speichern() {
    const temp = `${this.datei}.tmp`;
    await fs.writeFile(temp, JSON.stringify([...this.eintraege]), 'utf8');
    await fs.rename(temp, this.datei);
  }
}

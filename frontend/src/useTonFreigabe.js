import { useEffect } from 'react';

/**
 * Prüft lautlos, ob der Browser Ton ohne weitere Bedienung erlaubt, und meldet die Freigabe.
 *
 * Browser übernehmen die Bedienung der vorherigen Seite: Wer die Ansicht per Klick aus der
 * Übersicht der Webserver-Regie öffnet, hat den Ton damit bereits freigegeben. Ein AudioContext
 * wechselt nur dann von selbst nach `running`; beim Direktaufruf und nach dem Neuladen bleibt er
 * `suspended`.
 *
 * @param {boolean} pruefen          ob geprüft werden soll (Timer vorhanden, Ton noch nicht aktiv)
 * @param {() => void} beiFreigabe   wird aufgerufen, sobald Ton erlaubt ist (muss stabil sein)
 */
export function useTonFreigabe(pruefen, beiFreigabe) {
  useEffect(() => {
    const AudioContextKlasse = window.AudioContext || window.webkitAudioContext;
    if (!pruefen || !AudioContextKlasse) return undefined;

    const kontext = new AudioContextKlasse();
    const auswerten = () => {
      if (kontext.state === 'running') beiFreigabe();
    };
    kontext.onstatechange = auswerten;
    auswerten();

    return () => {
      kontext.onstatechange = null;
      kontext.close();
    };
  }, [pruefen, beiFreigabe]);
}

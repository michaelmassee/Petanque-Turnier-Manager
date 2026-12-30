import { useRef } from 'react';
import { alignPosition, transformOrigin } from './alignment';
import { useAutoFitScale } from './useAutoFit';

const GUELTIGE_ZUSTAENDE = ['inaktiv', 'laeuft', 'pausiert', 'beendet'];

function zustandsKlasse(timerZustand) {
  const zustand = (timerZustand ?? 'INAKTIV').toLowerCase();
  return `timer-zustand-${GUELTIGE_ZUSTAENDE.includes(zustand) ? zustand : 'inaktiv'}`;
}

// Ohne gesetzte Ausrichtung steht der Timer – anders als Tabellen – in der Panelmitte.
const horizontalOderMitte = (h) => (h === 'links' || h === 'rechts' ? h : 'mitte');
const vertikalOderMitte = (v) => (v === 'oben' || v === 'unten' ? v : 'mitte');

function TonHinweis({ timerAudio }) {
  const aktivieren = () => {
    timerAudio.aktivieren?.();
  };
  const keyDown = (event) => {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      event.stopPropagation();
      aktivieren();
    }
  };
  return (
    <div
      className={`timer-tonstatus${timerAudio.fehler ? ' timer-tonstatus-fehler' : ''}`}
      role="button"
      tabIndex={0}
      onPointerDown={(event) => event.stopPropagation()}
      onClick={aktivieren}
      onKeyDown={keyDown}
    >
      <div className="timer-tonstatus-titel">{timerAudio.titel || 'Kein Ton aktiv'}</div>
      <div className="timer-tonstatus-hinweis">{timerAudio.hinweis || 'OK drücken / antippen für Ton'}</div>
    </div>
  );
}

/**
 * Timer-Ansicht: skaliert Bezeichnung und Restzeit gemeinsam so weit, bis sie das Panel ausfüllen.
 * Der Ton-Hinweis hat eigenen Platz darunter; der Timer nutzt die verbleibende Fläche.
 *
 * @param {Object} props.table        Panelzustand mit den `timer*`-Feldern
 * @param {Object} [props.timerAudio] Zustand und Aktivierung des Gongs
 */
export default function TimerPanel({ table, timerAudio }) {
  const flaecheRef = useRef(null);
  const inhaltRef = useRef(null);
  // 100 % füllt das Panel bereits aus; größere Werte würden die Ziffern abschneiden.
  const zoom = Math.min(1, (table.zoom ?? 100) / 100);
  const scale = useAutoFitScale(flaecheRef, inhaltRef, { maxScale: Infinity, zoom });

  const hAlign = horizontalOderMitte(table.hAlign);
  const vAlign = vertikalOderMitte(table.vAlign);
  const { left, top, translateX, translateY } = alignPosition(hAlign, vAlign);

  return (
    <div
      className={`timer-panel ${zustandsKlasse(table.timerZustand)}`}
      style={table.timerHintergrundFarbe
        ? { backgroundColor: `${table.timerHintergrundFarbe}cc` }
        : undefined}
    >
      <div className="timer-aufbau">
        <div ref={flaecheRef} className="timer-flaeche">
          <div
            ref={inhaltRef}
            className="timer-inhalt"
            style={{
              left,
              top,
              transform: `translate(${translateX}, ${translateY}) scale(${scale})`,
              transformOrigin: transformOrigin(hAlign, vAlign),
            }}
          >
            {table.timerBezeichnung && (
              <div className="timer-bezeichnung">{table.timerBezeichnung}</div>
            )}
            <div className="timer-anzeige">{table.timerAnzeige}</div>
          </div>
        </div>
        {timerAudio?.vorhanden && !timerAudio.aktiv && <TonHinweis timerAudio={timerAudio} />}
      </div>
    </div>
  );
}

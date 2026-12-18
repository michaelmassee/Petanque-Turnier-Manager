/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.toolbar;

import java.util.Map;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.toolbar.strategie.FormuleXToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.JGJToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.KaskadeToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.KoToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.LigaToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.MaastrichterToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.NichtVerfuegbarToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.PouleToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.SchweizerToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.SupermeleeToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.TrainingToolbarStrategie;
import de.petanqueturniermanager.toolbar.strategie.TripTeteToolbarStrategie;

/**
 * Registry, die jedem {@link TurnierSystem} eine passende
 * {@link ITurnierSystemToolbarStrategie} zuordnet.
 */
public final class TurnierSystemToolbarStrategieRegistry {

    private static final ITurnierSystemToolbarStrategie FALLBACK = new NichtVerfuegbarToolbarStrategie();

    private static final Map<TurnierSystem, ITurnierSystemToolbarStrategie> REGISTRY = Map.ofEntries(
            Map.entry(TurnierSystem.SUPERMELEE,   new SupermeleeToolbarStrategie()),
            Map.entry(TurnierSystem.SCHWEIZER,    new SchweizerToolbarStrategie()),
            Map.entry(TurnierSystem.MAASTRICHTER, new MaastrichterToolbarStrategie()),
            Map.entry(TurnierSystem.POULE,        new PouleToolbarStrategie()),
            Map.entry(TurnierSystem.LIGA,         new LigaToolbarStrategie()),
            Map.entry(TurnierSystem.JGJ,          new JGJToolbarStrategie()),
            Map.entry(TurnierSystem.KO,           new KoToolbarStrategie()),
            Map.entry(TurnierSystem.KASKADE,      new KaskadeToolbarStrategie()),
            Map.entry(TurnierSystem.FORMULEX,     new FormuleXToolbarStrategie()),
            Map.entry(TurnierSystem.TRIPTETE,     new TripTeteToolbarStrategie()),
            Map.entry(TurnierSystem.TRAINING,     new TrainingToolbarStrategie())
    );

    private TurnierSystemToolbarStrategieRegistry() {
    }

    /**
     * Gibt die Strategie für das angegebene Turniersystem zurück.
     * Falls kein Eintrag existiert (z.B. {@code TurnierSystem.KEIN}),
     * wird der Fallback zurückgegeben.
     */
    public static ITurnierSystemToolbarStrategie get(TurnierSystem system) {
        if (system == null) {
            return FALLBACK;
        }
        return REGISTRY.getOrDefault(system, FALLBACK);
    }
}

/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.net.URI;

/**
 * Eine Seite des PTM-Handbuchs (GitHub-Wiki).
 *
 * @param slug  Seitenname im Wiki, z. B. {@code Schweizer-System}
 * @param titel Anzeigename aus der Wiki-Sidebar, z. B. {@code Schweizer System}
 * @param text  Seiteninhalt als Markdown
 */
public record WikiSeite(String slug, String titel, String text) {

    static final String WIKI_URL = "https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/";

    public WikiSeite {
        slug = slug == null ? "" : slug;
        titel = titel == null || titel.isBlank() ? slug : titel;
        text = text == null ? "" : text;
    }

    /** Link auf die Seite im Browser – so nennt die KI ihre Quelle. */
    public URI link() {
        return URI.create(WIKI_URL + slug);
    }
}

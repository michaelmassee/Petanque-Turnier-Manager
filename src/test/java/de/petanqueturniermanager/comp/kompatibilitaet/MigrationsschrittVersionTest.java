/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import de.petanqueturniermanager.comp.newrelease.VersionVergleicher;

/**
 * Kein Migrationsschritt darf eine höhere {@link DokumentMigration#abVersion()} haben als die Plugin-Version in
 * {@code description.xml}. Sonst ist das Dokument nach der Migration noch immer „älter" als der Schritt: Jeder Lauf
 * gilt erneut als Migration und schreibt die Plugin-Version wieder ins Dokument.
 * <p>
 * Schlägt der Test fehl, die Version in {@code description.xml} auf die Version des Schritts anheben.
 */
class MigrationsschrittVersionTest {

	private static final Path DESCRIPTION_XML = Path.of("description.xml");

	@Test
	void keinSchrittIstNeuerAlsDiePluginVersion() throws Exception {
		String pluginVersion = pluginVersionAusDescriptionXml();
		assertThat(VersionVergleicher.alsVersion(pluginVersion)).as("Plugin-Version in description.xml")
				.isPresent();

		SoftAssertions softly = new SoftAssertions();
		for (DokumentMigration schritt : DokumentKompatibilitaet.SCHRITTE) {
			softly.assertThat(VersionVergleicher.istAelterAls(pluginVersion, schritt.abVersion()))
					.as("%s ab %s ist neuer als die Plugin-Version %s in description.xml – Version anheben",
							schritt.getClass().getSimpleName(), schritt.abVersion(), pluginVersion)
					.isFalse();
		}
		softly.assertAll();
	}

	private static String pluginVersionAusDescriptionXml() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(false);
		Document doc = factory.newDocumentBuilder().parse(DESCRIPTION_XML.toFile());
		return XPathFactory.newInstance().newXPath().evaluate("/description/version/@value", doc).strip();
	}
}

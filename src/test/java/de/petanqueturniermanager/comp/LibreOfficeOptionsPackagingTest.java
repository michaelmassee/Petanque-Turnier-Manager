package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class LibreOfficeOptionsPackagingTest {

	private static final List<String> MANIFEST_EINTRAEGE = List.of(
			"registry/schema/org/openoffice/Office/Custom/PetanqueTurnierManager.xcs",
			"registry/data/org/openoffice/Office/Custom/PetanqueTurnierManager.xcu",
			"registry/data/org/openoffice/Office/OptionsDialog.xcu");

	@Test
	void optionsDateienSindImManifestEingetragen() throws Exception {
		String manifest = Files.readString(Path.of("META-INF/manifest.xml"));

		for (String eintrag : MANIFEST_EINTRAEGE) {
			assertThat(manifest)
					.as("Manifest-Eintrag fehlt: %s", eintrag)
					.contains("manifest:full-path=\"" + eintrag + "\"");
		}
	}

	@Test
	void toolbarUndSidebarIconsSindPaketiert() throws Exception {
		String manifest = Files.readString(Path.of("META-INF/manifest.xml"));
		assertThat(manifest).contains("registry/org/openoffice/Office/Addons_Z5_WhatsAppToolbar.xcu")
				.contains("registry/org/openoffice/Office/Addons_Z6_PtmOnlineToolbar.xcu");
		for (String xcuPfad : List.of("registry/org/openoffice/Office/Addons_Z2_Toolbar.xcu",
				"registry/org/openoffice/Office/Addons_Z3_SpieltagToolbar.xcu",
				"registry/org/openoffice/Office/Addons_Z4_TimerToolbar.xcu",
				"registry/org/openoffice/Office/Addons_Z5_WhatsAppToolbar.xcu",
				"registry/org/openoffice/Office/Addons_Z6_PtmOnlineToolbar.xcu")) {
			assertAlleOriginBilderExistieren(xcuPfad, "registry/org/openoffice/Office");
		}
		assertAlleOriginBilderExistieren("registry/org/openoffice/Office/UI/Sidebar.xcu",
				"registry/org/openoffice/Office/UI");
	}

	private static void assertAlleOriginBilderExistieren(String xcuPfad, String originPfad) throws Exception {
		String xcu = Files.readString(Path.of(xcuPfad));
		var matcher = Pattern.compile("%origin%/([^<]+\\.png)").matcher(xcu);
		assertThat(matcher.find())
				.as("Keine %origin%-PNG-Referenz in %s gefunden", xcuPfad)
				.isTrue();
		do {
			Path bild = quellPfadFuerOriginBild(originPfad, matcher.group(1));
			assertThat(bild)
					.as("Icon aus %s fehlt im paketierten OXT-Pfad: %s", xcuPfad, bild)
					.exists();
		} while (matcher.find());
	}

	private static Path quellPfadFuerOriginBild(String originPfad, String relativerBildPfad) {
		if ("registry/org/openoffice/Office".equals(originPfad)
				&& relativerBildPfad.startsWith("images/16/toolbar-")) {
			return Path.of("images/icons/png/16", relativerBildPfad.substring("images/16/".length()));
		}
		if ("registry/org/openoffice/Office".equals(originPfad)
				&& relativerBildPfad.startsWith("images/24/toolbar-")) {
			return Path.of("images/icons/png/24", relativerBildPfad.substring("images/24/".length()));
		}
		if ("registry/org/openoffice/Office/UI".equals(originPfad)
				&& relativerBildPfad.startsWith("images/")) {
			return Path.of("images", relativerBildPfad.substring("images/".length()));
		}
		return Path.of(originPfad, relativerBildPfad);
	}

	/**
	 * Jede Options-Event-Handler-Klasse MUSS in beiden Registrierungspfaden stehen:
	 * {@code PetanqueTurnierManager.components} (moderner UNO-Mechanismus) UND
	 * {@code RegistrationHandler.classes} ({@link RegistrationHandler#findServicesImplementationClasses()},
	 * von {@code __getComponentFactory} genutzt). Fehlt ein Handler in Letzterer, liefert
	 * {@code __getComponentFactory} {@code null}; LO erstellt die Optionsseite dann laut
	 * {@code cui/source/options/treeopt.cxx} ({@code ExtensionsTabPage::CreateDialogWithHandler})
	 * überhaupt nicht — die Seite bleibt komplett leer, ohne jede Fehlermeldung.
	 */
	@Test
	void optionsEventHandlerSindRegistriert() throws Exception {
		String components = Files.readString(Path.of("PetanqueTurnierManager.components"));
		String registration = Files.readString(
				Path.of("src/main/resources/de/petanqueturniermanager/comp/RegistrationHandler.classes"));

		for (String handler : List.of("PluginOptionsEventHandler", "WebserverRegieOptionsEventHandler",
				"CompositeViewsOptionsEventHandler", "FtpServerOptionsEventHandler",
				"WhatsAppChatOptionsEventHandler", "TabFarbenOptionsEventHandler", "KiOptionsEventHandler",
				"PtmOnlineOptionsEventHandler", "MeinVereinOptionsEventHandler")) {
			assertThat(components)
					.as("EventHandlerService fehlt in components: %s", handler)
					.contains("de.petanqueturniermanager.comp." + handler)
					.contains("de.petanqueturniermanager." + handler);
			assertThat(registration)
					.as("EventHandlerService fehlt in RegistrationHandler.classes: %s", handler)
					.contains("de.petanqueturniermanager.comp." + handler);
		}
	}

	@Test
	void optionsDialogVerweistAufHandlerUndXdls() throws Exception {
		String xcu = Files.readString(Path.of("registry/data/org/openoffice/Office/OptionsDialog.xcu"));
		Path pluginXdl = Path.of("registry/data/org/openoffice/Office/dialogs/PluginOptions.xdl");
		Path regieXdl = Path.of("registry/data/org/openoffice/Office/dialogs/WebserverRegieOptions.xdl");
		Path compositeViewsXdl = Path.of("registry/data/org/openoffice/Office/dialogs/CompositeViewsOptions.xdl");
		Path whatsAppXdl = Path.of("registry/data/org/openoffice/Office/dialogs/WhatsAppChatOptions.xdl");
		Path kiXdl = Path.of("registry/data/org/openoffice/Office/dialogs/KiOptions.xdl");
		Path ptmOnlineXdl = Path.of("registry/data/org/openoffice/Office/dialogs/PtmOnlineOptions.xdl");
		Path meinVereinXdl = Path.of("registry/data/org/openoffice/Office/dialogs/MeinVereinOptions.xdl");

		assertThat(xcu)
				.contains("PetanqueTurnierManager")
				.contains("%origin%/dialogs/PluginOptions.xdl")
				.contains("de.petanqueturniermanager.PluginOptionsEventHandler")
				.contains("%origin%/dialogs/WebserverRegieOptions.xdl")
				.contains("de.petanqueturniermanager.WebserverRegieOptionsEventHandler")
				.contains("%origin%/dialogs/CompositeViewsOptions.xdl")
				.contains("de.petanqueturniermanager.CompositeViewsOptionsEventHandler")
				.contains("%origin%/dialogs/WhatsAppChatOptions.xdl")
				.contains("de.petanqueturniermanager.WhatsAppChatOptionsEventHandler")
				.contains("%origin%/dialogs/KiOptions.xdl")
				.contains("de.petanqueturniermanager.KiOptionsEventHandler")
				.contains("%origin%/dialogs/PtmOnlineOptions.xdl")
				.contains("de.petanqueturniermanager.PtmOnlineOptionsEventHandler")
				.contains("%origin%/dialogs/MeinVereinOptions.xdl")
				.contains("de.petanqueturniermanager.MeinVereinOptionsEventHandler");
		assertThat(pluginXdl).exists();
		assertThat(meinVereinXdl).exists();
		assertThat(regieXdl).exists();
		assertThat(compositeViewsXdl).exists();
		assertThat(whatsAppXdl).exists();
		assertThat(kiXdl).exists();
		assertThat(ptmOnlineXdl).exists();
	}

	@Test
	void ptmOnlineOptionsSeiteIstPaketiert() throws Exception {
		String schema = Files.readString(
				Path.of("registry/schema/org/openoffice/Office/Custom/PetanqueTurnierManager.xcs"));
		String data = Files.readString(
				Path.of("registry/data/org/openoffice/Office/Custom/PetanqueTurnierManager.xcu"));
		String xdl = Files.readString(Path.of("registry/data/org/openoffice/Office/dialogs/PtmOnlineOptions.xdl"));

		assertThat(schema)
				.contains("oor:name=\"PtmOnline\"")
				.contains("oor:name=\"ApiKey\"")
				.contains("oor:name=\"BaseUrl\"");
		assertThat(data).contains("<node oor:name=\"PtmOnline\">");
		assertThat(xdl)
				.contains("dlg:id=\"PtmOnlineApiKeyFeld\"")
				.contains("dlg:id=\"PtmOnlineBaseUrlFeld\"")
				.contains("dlg:id=\"PtmOnlineVerbindungTesten\"")
				.contains("dlg:id=\"PtmOnlineTrennen\"")
				.contains("dlg:id=\"PtmOnlineStatus\"");
	}

	@Test
	void kiAssistentIstPaketiert() throws Exception {
		String manifest = Files.readString(Path.of("META-INF/manifest.xml"));
		String schema = Files.readString(
				Path.of("registry/schema/org/openoffice/Office/Custom/PetanqueTurnierManager.xcs"));
		String data = Files.readString(
				Path.of("registry/data/org/openoffice/Office/Custom/PetanqueTurnierManager.xcu"));
		String addons = Files.readString(Path.of("registry/org/openoffice/Office/Addons_X5_KI.xcu"));
		String xdl = Files.readString(Path.of("registry/data/org/openoffice/Office/dialogs/KiOptions.xdl"));

		assertThat(manifest).contains("registry/org/openoffice/Office/Addons_X5_KI.xcu");
		assertThat(schema)
				.contains("oor:name=\"KiAssistent\"")
				.contains("oor:name=\"Provider\"")
				.contains("oor:name=\"ApiKey\"")
				.contains("oor:name=\"ApiKeyOpenAi\"")
				.contains("oor:name=\"ApiKeyGemini\"")
				.contains("oor:name=\"ApiKeyClaude\"")
				.contains("oor:name=\"Model\"")
				.contains("oor:name=\"BaseUrl\"")
				.contains("oor:name=\"TimeoutSeconds\"")
				.contains("oor:name=\"FullContext\"");
		assertThat(data).contains("<node oor:name=\"KiAssistent\">");
		assertThat(addons).contains("ptm:ki_hilfe");
		assertThat(xdl)
				.contains("dlg:id=\"KiSetupHint\"")
				.contains("dlg:id=\"KiAnbieter\"")
				.contains("dlg:id=\"KiApiKeyOeffnen\"")
				.contains("dlg:id=\"KiStandardwerte\"")
				.contains("dlg:id=\"KiPruefen\"")
				.contains("dlg:id=\"KiApiKey\"")
				.contains("dlg:id=\"KiApiKeyHelp\"")
				.contains("dlg:id=\"KiModel\"")
				.contains("dlg:id=\"KiBaseUrl\"")
				.contains("dlg:id=\"KiStatus\"")
				.contains("dlg:id=\"KiFullContext\"");
	}

	@Test
	void compositeViewsOptionsSeiteIstPaketiert() throws Exception {
		String xcu = Files.readString(Path.of("registry/data/org/openoffice/Office/OptionsDialog.xcu"));
		String compositeViewsXdl = Files.readString(
				Path.of("registry/data/org/openoffice/Office/dialogs/CompositeViewsOptions.xdl"));

		assertThat(xcu)
				.contains("de.petanqueturniermanager.options.compositeviews")
				.contains("de.petanqueturniermanager.compositeviews");
		assertThat(compositeViewsXdl)
				.contains("dlg:id=\"CompositeViewsLabel\"")
				.contains("dlg:id=\"WebserverAktiv\"")
				.contains("dlg:id=\"CompositeViewsListe\"")
				.contains("dlg:id=\"CompositeViewsHinzufuegen\"")
				.contains("dlg:id=\"CompositeViewsBearbeiten\"")
				.contains("dlg:id=\"CompositeViewsLoeschen\"");
	}

	@Test
	void altesWebserverKonfigurationsKommandoIstAusMenueEntfernt() throws Exception {
		String addons = Files.readString(Path.of("registry/org/openoffice/Office/Addons_X3_Webserver.xcu"));

		assertThat(addons).doesNotContain("ptm:webserver_konfiguration");
	}

	@Test
	void webserverRegieOptionenSindInLibreOfficeKonfigurationUndDialogPaketiert() throws Exception {
		String schema = Files.readString(
				Path.of("registry/schema/org/openoffice/Office/Custom/PetanqueTurnierManager.xcs"));
		String data = Files.readString(
				Path.of("registry/data/org/openoffice/Office/Custom/PetanqueTurnierManager.xcu"));
		String regieXdl = Files.readString(
				Path.of("registry/data/org/openoffice/Office/dialogs/WebserverRegieOptions.xdl"));
		String pluginXdl = Files.readString(Path.of("registry/data/org/openoffice/Office/dialogs/PluginOptions.xdl"));

		assertThat(schema)
				.contains("oor:name=\"WebserverRegie\"")
				.contains("oor:name=\"Active\"")
				.contains("oor:name=\"Port\"")
				.contains("oor:name=\"TargetsJson\"")
				.contains("oor:name=\"LegacyPropertiesImported\"");
		assertThat(data)
				.contains("<node oor:name=\"WebserverRegie\">")
				.contains("<prop oor:name=\"Active\">")
				.contains("<prop oor:name=\"Port\">")
				.contains("<prop oor:name=\"TargetsJson\">")
				.contains("<prop oor:name=\"LegacyPropertiesImported\">");
		assertThat(regieXdl)
				.contains("dlg:id=\"WebserverRegieLabel\"")
				.contains("dlg:id=\"WebserverRegieActive\"")
				.contains("dlg:id=\"WebserverRegiePortLabel\"")
				.contains("dlg:id=\"WebserverRegiePort\"");
		assertThat(pluginXdl).doesNotContain("WebserverRegie");
	}

	@Test
	void altesPluginKonfigurationsKommandoIstAusMenueEntfernt() throws Exception {
		String addons = Files.readString(Path.of("registry/org/openoffice/Office/Addons_Y2_Info.xcu"));

		assertThat(addons).doesNotContain("ptm:pluginKonfiguration");
	}
}

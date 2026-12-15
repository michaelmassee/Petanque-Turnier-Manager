package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

class GeminiClientTest {

    private static final KiAnfrage ANFRAGE = new KiAnfrage("System", List.of(
            KiNachricht.frage("Erste Frage"), KiNachricht.antwort("Erste Antwort"), KiNachricht.frage("Hallo")));

    @Test
    void requestJsonNutztSystemInstructionUndRollenImVerlauf() {
        var optionen = new KiOptionen(
                KiAnbieter.GEMINI, "", "gm-test", "", "gemini-test",
                "https://generativelanguage.googleapis.com/v1beta", 30, true);
        var json = JsonParser.parseString(new GeminiClient(optionen).requestJson(ANFRAGE)).getAsJsonObject();

        var systemParts = json.getAsJsonObject("systemInstruction").getAsJsonArray("parts");
        assertThat(systemParts.get(0).getAsJsonObject().get("text").getAsString()).isEqualTo("System");
        var contents = json.getAsJsonArray("contents");
        assertThat(contents).hasSize(3);
        assertThat(contents.get(1).getAsJsonObject().get("role").getAsString()).isEqualTo("model");
        var letzte = contents.get(2).getAsJsonObject();
        assertThat(letzte.get("role").getAsString()).isEqualTo("user");
        assertThat(letzte.getAsJsonArray("parts").get(0).getAsJsonObject().get("text").getAsString())
                .isEqualTo("Hallo");
    }

    @Test
    void responseTextLiestCandidatesContentParts() {
        String body = """
                {
                  "candidates": [
                    {"content": {"parts": [{"text": "Antwort"}]}}
                  ]
                }
                """;

        assertThat(GeminiClient.responseText(body)).isEqualTo("Antwort");
    }

    @Test
    void modelIdsFiltertAufGenerateContentUndEntferntPrefix() {
        String body = """
                {
                  "models": [
                    {"name": "models/gemini-flash-latest", "supportedGenerationMethods": ["generateContent"]},
                    {"name": "models/text-embedding-004", "supportedGenerationMethods": ["embedContent"]}
                  ]
                }
                """;

        assertThat(GeminiClient.modelIds(body)).containsExactly("gemini-flash-latest");
    }
}

package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

class OpenAiClientTest {

    private static final KiAnfrage ANFRAGE = new KiAnfrage("System", List.of(
            KiNachricht.frage("Erste Frage"), KiNachricht.antwort("Erste Antwort"), KiNachricht.frage("Hallo")));

    @Test
    void requestJsonNutztResponsesApiParameterOhneServerStorage() {
        var optionen = new KiOptionen(
                KiAnbieter.OPENAI, "sk-test", "", "", "gpt-test", "https://api.openai.com/v1", 30, true);
        var json = JsonParser.parseString(new OpenAiClient(optionen).requestJson(ANFRAGE)).getAsJsonObject();

        assertThat(json.get("model").getAsString()).isEqualTo("gpt-test");
        assertThat(json.get("store").getAsBoolean()).isFalse();
        assertThat(json.get("instructions").getAsString()).isEqualTo("System");
        var input = json.getAsJsonArray("input");
        assertThat(input).hasSize(3);
        assertThat(input.get(1).getAsJsonObject().get("role").getAsString()).isEqualTo("assistant");
        assertThat(input.get(2).getAsJsonObject().get("content").getAsString()).isEqualTo("Hallo");
    }

    @Test
    void responseTextLiestOutputContent() {
        String body = """
                {
                  "output": [
                    {"content": [{"type": "output_text", "text": "Antwort"}]}
                  ]
                }
                """;

        assertThat(OpenAiClient.responseText(body)).isEqualTo("Antwort");
    }

    @Test
    void modelIdsLiestUndSortiertDataIds() {
        String body = """
                {
                  "data": [
                    {"id": "gpt-5.5"},
                    {"id": "gpt-4o"}
                  ]
                }
                """;

        assertThat(OpenAiClient.modelIds(body)).containsExactly("gpt-4o", "gpt-5.5");
    }
}

package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

class ClaudeClientTest {

    private static final KiAnfrage ANFRAGE = new KiAnfrage("System", List.of(
            KiNachricht.frage("Erste Frage"), KiNachricht.antwort("Erste Antwort"), KiNachricht.frage("Hallo")));

    @Test
    void requestJsonNutztMessagesApiMitVerlaufUndGecachtemSystemText() {
        var optionen = new KiOptionen(
                KiAnbieter.CLAUDE, "", "", "sk-ant-test", "claude-test", "https://api.anthropic.com", 30, true);
        var json = JsonParser.parseString(new ClaudeClient(optionen).requestJson(ANFRAGE)).getAsJsonObject();

        assertThat(json.get("model").getAsString()).isEqualTo("claude-test");
        assertThat(json.get("max_tokens").getAsInt()).isPositive();
        var system = json.getAsJsonArray("system").get(0).getAsJsonObject();
        assertThat(system.get("text").getAsString()).isEqualTo("System");
        assertThat(system.getAsJsonObject("cache_control").get("type").getAsString()).isEqualTo("ephemeral");
        var messages = json.getAsJsonArray("messages");
        assertThat(messages).hasSize(3);
        assertThat(messages.get(1).getAsJsonObject().get("role").getAsString()).isEqualTo("assistant");
        var letzte = messages.get(2).getAsJsonObject();
        assertThat(letzte.get("role").getAsString()).isEqualTo("user");
        assertThat(letzte.get("content").getAsString()).isEqualTo("Hallo");
    }

    @Test
    void responseTextLiestContentTextBloecke() {
        String body = """
                {
                  "content": [
                    {"type": "text", "text": "Antwort"}
                  ]
                }
                """;

        assertThat(ClaudeClient.responseText(body)).isEqualTo("Antwort");
    }

    @Test
    void modelIdsLiestUndSortiertDataIds() {
        String body = """
                {
                  "data": [
                    {"id": "claude-sonnet-5"},
                    {"id": "claude-haiku-4-5"}
                  ]
                }
                """;

        assertThat(ClaudeClient.modelIds(body)).containsExactly("claude-haiku-4-5", "claude-sonnet-5");
    }
}

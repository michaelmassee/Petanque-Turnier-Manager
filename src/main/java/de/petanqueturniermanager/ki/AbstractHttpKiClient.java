/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import com.google.gson.Gson;

/**
 * Gemeinsame HTTP-Orchestrierung (Request-Aufbau, Statuscode-Pruefung, Basis-URL-Normalisierung)
 * fuer alle KI-Anbieter-Clients. Ein Interrupt des aufrufenden Threads bricht die
 * laufende HTTP-Anfrage ab – darueber beendet der Dialog eine Frage per „Abbrechen“. Anbieterspezifisch bleiben nur Endpunkte, Auth-Header und
 * JSON-Formate (Request-Body sowie Antwort-/Modell-Parsing) in den Subklassen.
 */
abstract class AbstractHttpKiClient implements KiClient {

    static final Gson GSON = new Gson();

    private final HttpClient httpClient;
    final KiOptionen optionen;

    AbstractHttpKiClient(KiOptionen optionen) {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(optionen.timeoutSekunden()))
                .build(), optionen);
    }

    AbstractHttpKiClient(HttpClient httpClient, KiOptionen optionen) {
        this.httpClient = httpClient;
        this.optionen = optionen;
    }

    abstract String anbieterName();

    abstract URI endpoint();

    abstract URI modelleEndpoint();

    abstract HttpRequest.Builder authHeader(HttpRequest.Builder builder);

    abstract String requestJson(KiAnfrage anfrage);

    abstract String parseResponseText(String body);

    abstract List<String> parseModelIds(String body);

    @Override
    public final String erstelleAntwort(KiAnfrage anfrage) throws IOException, InterruptedException {
        pruefeKonfiguration();
        HttpRequest request = authHeader(HttpRequest.newBuilder(endpoint())
                .timeout(Duration.ofSeconds(optionen.timeoutSekunden())))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson(anfrage)))
                .build();
        return parseResponseText(sende(request).body());
    }

    @Override
    public final List<String> listeModelle() throws IOException, InterruptedException {
        pruefeKonfiguration();
        HttpRequest request = authHeader(HttpRequest.newBuilder(modelleEndpoint())
                .timeout(Duration.ofSeconds(optionen.timeoutSekunden())))
                .GET()
                .build();
        return parseModelIds(sende(request).body());
    }

    private void pruefeKonfiguration() {
        if (!optionen.istApiVollstaendig()) {
            throw new IllegalStateException(anbieterName() + " API-Konfiguration ist unvollstaendig");
        }
    }

    private HttpResponse<String> sende(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = warteAufAntwort(
                httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new KiApiException(anbieterName(), response.statusCode(), response.body());
        }
        return response;
    }

    private static HttpResponse<String> warteAufAntwort(CompletableFuture<HttpResponse<String>> abruf)
            throws IOException, InterruptedException {
        try {
            return abruf.get();
        } catch (InterruptedException e) {
            abruf.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            Throwable ursache = e.getCause();
            if (ursache instanceof IOException ioException) {
                throw ioException;
            }
            throw new IOException(ursache);
        }
    }

    final String basisUrl() {
        return optionen.baseUrl().endsWith("/")
                ? optionen.baseUrl().substring(0, optionen.baseUrl().length() - 1)
                : optionen.baseUrl();
    }
}

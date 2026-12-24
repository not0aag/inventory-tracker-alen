package com.example.inventory.alert;

import com.example.inventory.model.Alert;
import com.example.inventory.util.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Optional webhook publisher. Failures are logged and never abort a stock change. */
public final class WebhookAlertChannel implements AlertChannel {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookAlertChannel.class);

    private final URI uri;
    private final HttpClient client;

    public WebhookAlertChannel(String url) {
        this.uri = URI.create(url);
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    @Override
    public void publish(Alert alert) {
        try {
            String body = JsonMapper.mapper().writeValueAsString(alert);
            HttpRequest request =
                    HttpRequest.newBuilder(uri)
                            .timeout(Duration.ofSeconds(5))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(body))
                            .build();
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                LOG.warn("Webhook {} returned {}", uri, response.statusCode());
            }
        } catch (Exception ex) {
            LOG.warn("Webhook publish failed: {}", ex.getMessage());
        }
    }
}

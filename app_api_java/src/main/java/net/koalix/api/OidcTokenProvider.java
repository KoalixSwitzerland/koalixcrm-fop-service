package net.koalix.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

/**
 * OIDC M2M client_credentials token provider with discovery + caching.
 *
 * <p>Discovers the token endpoint from
 * {@code ${issuer}/.well-known/openid-configuration} on first call, then
 * caches both the token endpoint and the access token until
 * {@code exp - 30 s}.
 *
 * <p>No {@code scope} is requested. Keycloak's client_credentials grant derives
 * scopes from the service account's roles and rejects unknown scope values with
 * {@code 400 invalid_scope}. This mirrors the WFS M2M client
 * ({@code qq_wfs_utils/api_components/base_api_client.py}), which builds the
 * same three-field payload, so both services behave identically.
 *
 * <p>Thread-safe: the cached token is held in an {@link AtomicReference}.
 */
public class OidcTokenProvider {

    private static final Logger LOG = LoggerFactory.getLogger(OidcTokenProvider.class);
    private static final Duration TOKEN_SAFETY_MARGIN = Duration.ofSeconds(30);

    private final String issuer;
    private final String clientId;
    private final String clientSecret;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    private final AtomicReference<String> tokenEndpoint = new AtomicReference<>();
    private final AtomicReference<CachedToken> cached = new AtomicReference<>();

    public OidcTokenProvider(String issuer, String clientId, String clientSecret,
                             WebClient webClient, ObjectMapper objectMapper) {
        this.issuer = issuer;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.webClient = webClient;
        this.objectMapper = objectMapper;
    }

    public String accessToken() {
        var current = cached.get();
        if (current != null && Instant.now().isBefore(current.expiresAt.minus(TOKEN_SAFETY_MARGIN))) {
            return current.accessToken;
        }
        return refresh();
    }

    public String refresh() {
        var ep = tokenEndpoint.get();
        if (ep == null) {
            ep = discoverTokenEndpoint();
            tokenEndpoint.set(ep);
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        JsonNode response;
        try {
            response = webClient.post()
                    .uri(ep)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(BodyInserters.fromFormData(form))
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block();
        } catch (WebClientResponseException e) {
            // The body carries OAuth's `error` / `error_description`, which the bare
            // status code hides — without it a 400/401 here is undiagnosable.
            throw new IllegalStateException(
                    "OIDC token request to " + ep + " failed with " + e.getStatusCode()
                            + ": " + e.getResponseBodyAsString(), e);
        }
        if (response == null || !response.hasNonNull("access_token")) {
            throw new IllegalStateException("OIDC token endpoint returned no access_token");
        }
        int expiresIn = response.path("expires_in").asInt(300);
        String token = response.get("access_token").asText();
        Instant expiresAt = Instant.now().plusSeconds(expiresIn);
        cached.set(new CachedToken(token, expiresAt));
        LOG.debug("Refreshed OIDC token, expires at {}", expiresAt);
        return token;
    }

    private String discoverTokenEndpoint() {
        String url = issuer.replaceAll("/+$", "") + "/.well-known/openid-configuration";
        JsonNode doc;
        try {
            doc = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block();
        } catch (WebClientResponseException e) {
            throw new IllegalStateException(
                    "OIDC discovery at " + url + " failed with " + e.getStatusCode()
                            + ": " + e.getResponseBodyAsString(), e);
        }
        if (doc == null || !doc.hasNonNull("token_endpoint")) {
            throw new IllegalStateException("OIDC discovery document has no token_endpoint: " + url);
        }
        return doc.get("token_endpoint").asText();
    }

    private record CachedToken(String accessToken, Instant expiresAt) {
    }
}

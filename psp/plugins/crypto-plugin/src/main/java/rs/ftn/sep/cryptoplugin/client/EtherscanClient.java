package rs.ftn.sep.cryptoplugin.client;

import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.cryptoplugin.config.PluginProperties;
import rs.ftn.sep.cryptoplugin.dto.EthTransaction;
import rs.ftn.sep.cryptoplugin.exception.PluginException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
public class EtherscanClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(4);
    private static final String LAST_TRANSACTIONS = "?chainid={chain}&module=account&action=txlist&address={address}"
            + "&page=1&offset=1000&sort=desc&apikey={key}";

    private final PluginProperties props;
    private final JsonMapper mapper;
    private final RestClient rest;

    public EtherscanClient(PluginProperties props, JsonMapper mapper, RestClient.Builder builder) {
        this.props = props;
        this.mapper = mapper;
        this.rest = builder
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.defaults().withTimeouts(TIMEOUT, TIMEOUT)))
                .build();
    }

    private record Response(JsonNode result) {
    }

    public List<EthTransaction> transactions(String address) {
        Response response;
        try {
            response = rest.get()
                    .uri(props.etherscanUrl() + LAST_TRANSACTIONS, props.chainId(), address, props.etherscanApiKey().trim())
                    .retrieve()
                    .body(Response.class);
        } catch (RestClientException e) {
            log.warn("Etherscan nije dostupan: {}", e.getMessage());
            throw unavailable();
        }
        if (response == null || response.result() == null || !response.result().isArray()) {
            log.warn("Etherscan je odbio zahtev: {}", response == null ? null : response.result());
            throw unavailable();
        }
        return List.of(mapper.treeToValue(response.result(), EthTransaction[].class));
    }

    private static PluginException unavailable() {
        return new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "ETHERSCAN_UNAVAILABLE");
    }
}

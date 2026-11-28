package br.edu.ifce.sd.web.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record WebProperties(
        String serverName,
        String coordinatorUrl,
        List<String> blockchainNodes,
        int httpTimeoutMs
) {

    public WebProperties {
        blockchainNodes = blockchainNodes == null ? List.of() : List.copyOf(blockchainNodes);
    }
}

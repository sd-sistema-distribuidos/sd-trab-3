package br.edu.ifce.sd.blockchain.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "node")
public record NodeProperties(
        String id,
        NodeRole role,
        String coordinatorUrl,
        List<String> peers,
        String dataDir,
        int httpTimeoutMs,
        long syncIntervalMs
) {

    public NodeProperties {
        peers = peers == null ? List.of() : List.copyOf(peers);
    }

    public boolean isCoordinator() {
        return role == NodeRole.COORDINATOR;
    }
}

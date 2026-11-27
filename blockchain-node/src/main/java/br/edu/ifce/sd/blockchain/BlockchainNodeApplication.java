package br.edu.ifce.sd.blockchain;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(NodeProperties.class)
public class BlockchainNodeApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlockchainNodeApplication.class, args);
    }
}

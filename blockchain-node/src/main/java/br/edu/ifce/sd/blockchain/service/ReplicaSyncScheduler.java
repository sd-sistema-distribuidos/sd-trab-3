package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Recuperação de réplicas (RD06): sincroniza a cadeia completa com o coordenador
 * na inicialização e, depois, periodicamente ({@code node.sync-interval-ms}),
 * cobrindo tanto o retorno da réplica quanto o retorno do coordenador.
 *
 * <p>A validação da cadeia recebida e a decisão de substituir a local ficam em
 * {@link ReplicaService#syncFromCoordinator()}. No coordenador, nada é feito.
 */
@Component
public class ReplicaSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReplicaSyncScheduler.class);

    private final ReplicaService replicaService;
    private final NodeProperties properties;

    public ReplicaSyncScheduler(ReplicaService replicaService, NodeProperties properties) {
        this.replicaService = replicaService;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        if (properties.isCoordinator()) {
            return;
        }
        ReplicaService.SyncResult result = replicaService.syncFromCoordinator();
        log.info("Sincronização inicial com o coordenador {}: {}", properties.coordinatorUrl(), result);
    }

    @Scheduled(initialDelayString = "${node.sync-interval-ms}", fixedDelayString = "${node.sync-interval-ms}")
    public void syncPeriodically() {
        if (properties.isCoordinator()) {
            return;
        }
        ReplicaService.SyncResult result = replicaService.syncFromCoordinator();
        if (result == ReplicaService.SyncResult.UPDATED) {
            log.info("Sincronização periódica atualizou a cadeia local");
        } else {
            log.debug("Sincronização periódica: {}", result);
        }
    }
}

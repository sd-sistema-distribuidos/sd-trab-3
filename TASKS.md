# Tasks — Cluster de Alta Disponibilidade com Armazenamento em Blockchain

Stack: Java 21 + Spring Boot 3.5 (Maven multi-módulo), HAProxy, Docker Compose. Frontend em projeto separado (`frontend/`): HTML/CSS/JS puros servidos por Nginx.

## Arquitetura alvo

| Serviço       | Módulo            | Porta interna | Papel                                   |
|---------------|-------------------|---------------|-----------------------------------------|
| `haproxy`     | `haproxy/`        | 80 (host 8080)| Entrada única: `/api/*` → web1/web2 (Round Robin), resto → frontend |
| `frontend`    | `frontend/`       | 80            | Interface gráfica estática (Nginx)      |
| `web1`, `web2`| `web-app`         | 8080          | Aplicação web (sem estado)              |
| `blockchain1` | `blockchain-node` | 8081          | Nó coordenador                          |
| `blockchain2` | `blockchain-node` | 8081          | Réplica                                 |
| `blockchain3` | `blockchain-node` | 8081          | Réplica                                 |

Cada nó tem volume Docker próprio (`blockchain1-data`, `blockchain2-data`, `blockchain3-data`).

O navegador acessa somente o HAProxy (mesma origem para página e API, sem necessidade de CORS). O contêiner `frontend` é um componente extra em relação aos 6 do enunciado, usado apenas para servir arquivos estáticos.

---

## Task 01 — Estrutura inicial do projeto
- [x] POM pai com módulos `blockchain-node` e `web-app` (Java 21, Spring Boot 3.5).
- [x] Classe principal e `application.yml` de cada módulo, configurados por variáveis de ambiente (`NODE_ID`, `NODE_ROLE`, `COORDINATOR_URL`, `PEERS`, `DATA_DIR`, `SERVER_NAME`, `BLOCKCHAIN_NODES`).
- [x] Spring Boot Actuator para health check (`/actuator/health`).
- [x] Dockerfile multi-stage de cada módulo.
- [x] `docker-compose.yml` com os 6 contêineres do enunciado + `frontend`, rede e volumes independentes.
- [x] `haproxy/haproxy.cfg` com Round Robin e health checks; roteamento por caminho (`/api` → web, demais → frontend).
- [x] Projeto `frontend/` (Nginx + `index.html` inicial) com Dockerfile próprio.
- [x] `.gitignore`.

## Task 02 — Modelo de bloco e hash (blockchain-node)
- [x] `Block` com `index`, `timestamp`, `data`, `previousHash`, `hash`.
- [x] `BlockData` com `operacao` (`CADASTRO` | `TRANSFERENCIA`), `imovelId`, `endereco`, `proprietario`, `proprietarioAnterior` (opcional).
- [x] `HashService`: SHA-256 sobre representação determinística (JSON canônico com chaves ordenadas, sem o campo `hash`).
- [x] Bloco gênese fixo (timestamp e dados constantes) idêntico em todos os nós.
- [x] Testes unitários do hash (mesma entrada → mesmo hash; alterar campo → hash diferente).

## Task 03 — Persistência em JSON (blockchain-node) — RD07
- [x] `ChainRepository` lendo/gravando `${DATA_DIR}/chain.json`.
- [x] Gravação atômica (arquivo temporário + `move` atômico).
- [x] Na inicialização: se o arquivo não existir, criar com o bloco gênese.
- [x] Leitura sempre a partir do disco na validação, para permitir detectar adulteração manual (cenário T08).

## Task 04 — Validação da cadeia — RF06 / seção 5.5
- [x] `ChainValidator` verificando: hash de cada bloco confere com o conteúdo; `previousHash` confere com o bloco anterior; `index` sequencial; gênese igual ao esperado.
- [x] Resultado detalhado: `valid`, `invalidBlockIndex`, `reason`.
- [x] Testes unitários (cadeia íntegra, bloco adulterado, sequência quebrada).

## Task 05 — API REST de leitura do nó — RD03
- [x] `GET /api/chain` → cadeia confirmada completa.
- [x] `GET /api/chain/validate` → resultado da validação.
- [x] `GET /api/status` → `nodeId`, `role`, `height`, `lastHash`, `valid`.

## Task 06 — Escrita no coordenador e confirmação por maioria — RD04 / RD05
- [x] `POST /api/blocks` (apenas no coordenador; réplica responde 409/403).
- [x] Escritas processadas sequencialmente (lock/fila única).
- [x] Fluxo: cria bloco candidato → envia `POST /api/replicate` às réplicas → se ≥1 réplica confirmar, persiste localmente e responde 201; caso contrário descarta o bloco e responde 503 (escrita bloqueada).
- [x] Timeouts curtos nas chamadas HTTP entre nós.
- [x] Bloco não confirmado nunca aparece em `GET /api/chain`.

## Task 07 — Recebimento de blocos na réplica
- [x] `POST /api/replicate`: valida `index == altura+1`, `previousHash` e hash; persiste e confirma.
- [x] Se a réplica estiver atrasada (índice maior que o esperado) → sincroniza a cadeia completa com o coordenador (Task 08) e então aceita.
- [x] Rejeita blocos inválidos com erro.

## Task 08 — Recuperação de nós — RD06
- [x] Na inicialização da réplica: `GET {COORDINATOR_URL}/api/chain`.
- [x] Validar a cadeia recebida antes de substituir a local; substituir apenas se válida e maior/diferente.
- [x] Sincronização periódica agendada (ex.: a cada 10 s) para cobrir o retorno do coordenador.

## Task 09 — Cliente da blockchain na aplicação web — RD03 / RD08
- [x] `BlockchainClient` com a lista de nós (`BLOCKCHAIN_NODES`) e a identificação do coordenador.
- [x] Leituras: tentar coordenador e, em falha, as réplicas (failover); usar a primeira resposta disponível.
- [x] Escritas: sempre no coordenador; repassar erro 503 como "escrita bloqueada".
- [x] Nenhum armazenamento local persistente na aplicação web.

## Task 10 — Regras de negócio de imóveis (web-app) — RF01 a RF04
- [x] Projeção dos imóveis a partir da cadeia (estado atual = último bloco de cada `imovelId`).
- [x] RF01 Cadastro: valida campos obrigatórios e ID único; gera bloco `CADASTRO` com data/hora.
- [x] RF02 Listagem: imóveis com proprietário atual.
- [x] RF03 Transferência: imóvel existente e novo proprietário diferente do atual; gera bloco `TRANSFERENCIA`.
- [x] RF04 Histórico: blocos do imóvel em ordem cronológica.
- [x] Endpoints REST: `POST /api/imoveis`, `GET /api/imoveis`, `POST /api/imoveis/{id}/transferencias`, `GET /api/imoveis/{id}/historico`.

## Task 11 — Blockchain, integridade, identificação e monitoramento (web-app) — RF05 a RF08
- [x] `GET /api/blockchain` → blocos com dados e hashes (RF05).
- [x] `GET /api/blockchain/integridade` → validação de cada nó disponível (RF06).
- [x] Todas as respostas com header `X-Server-Name` e campo `servidor` (RF07: "Requisição atendida pelo servidor WEB-01").
- [x] `GET /api/nos` → status dos 3 nós (disponível/indisponível, papel, altura) (RF08).

## Task 12 — Interface gráfica — seção 7
- [x] Página única em `frontend/` (`index.html`, `styles.css`, `app.js`) com abas/seções: cadastro, listagem, transferência, histórico, blockchain, integridade, monitoramento.
- [x] Chamadas via `fetch` para caminhos relativos `/api/...` (passando pelo HAProxy).
- [x] Atualizar o `Dockerfile` do frontend para copiar todos os arquivos estáticos.
- [x] Rodapé/banner mostrando a instância que atendeu cada requisição.
- [x] Mensagens claras para "escrita bloqueada" e "nenhum nó disponível".

## Task 13 — HAProxy — RD01 / RD02
- [x] `balance roundrobin` entre `web1` e `web2`.
- [x] `option httpchk GET /actuator/health` com `inter` curto e `fall`/`rise`.
- [x] Página de estatísticas do HAProxy (opcional, útil na apresentação).
- [x] Desabilitar cache/keep-alive que impeçam a alternância visível entre instâncias.
- [x] Conferir roteamento `/api` → `web_servers` e demais caminhos → `frontend_static`.

## Task 14 — Docker Compose final — RD07
- [x] Ajustar dependências, healthchecks e políticas de restart.
- [x] Confirmar volumes nomeados independentes por nó.
- [x] Validar `docker compose up --build` do zero.

## Task 15 — Roteiro e scripts dos cenários de teste — seção 9
- [x] Script/roteiro para T01–T10 (`scripts/`), incluindo:
  - T03: laço de `curl` mostrando alternância WEB-01/WEB-02.
  - T05/T06/T10: `docker compose stop blockchainN`.
  - T07: parar réplica, escrever, religar e comparar alturas.
  - T08: alterar `chain.json` dentro do volume sem recalcular hashes.
  - T09: `docker compose down` + `up` e conferir dados.

## Task 16 — Documentação
- [x] `README.md` com arquitetura, como executar, endpoints e roteiro da apresentação.

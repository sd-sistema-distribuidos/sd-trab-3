# Cluster de Alta Disponibilidade com Armazenamento em Blockchain

Sistema de **registro de imóveis** distribuído. Cada cadastro e cada transferência de propriedade vira um bloco de uma blockchain simplificada, replicada em três nós. Na frente, duas instâncias web sem estado ficam atrás de um balanceador HAProxy.

Trabalho prático de Sistemas Distribuídos (IFCE – Ciência da Computação).

**Stack:** Java 21 · Spring Boot 3.5 · HAProxy 2.9 · Nginx · HTML/CSS/JS puros · Docker Compose

---

## Sumário

- [Arquitetura](#arquitetura)
- [Como executar](#como-executar)
- [Interface](#interface)
- [API](#api)
- [Como funciona](#como-funciona)
- [Requisitos atendidos](#requisitos-atendidos)
- [Testes](#testes)
- [Roteiro da apresentação](#roteiro-da-apresentação)
- [Estrutura do repositório](#estrutura-do-repositório)
- [Configuração](#configuração)

---

## Arquitetura

```mermaid
flowchart TB
    U([Usuário / navegador]) -->|":8080"| H[HAProxy<br/>Round Robin + health check]
    H -->|"/ (páginas)"| F[frontend<br/>Nginx]
    H -->|"/api/*"| W1[web1<br/>WEB-01]
    H -->|"/api/*"| W2[web2<br/>WEB-02]

    W1 & W2 -->|"escritas"| B1
    W1 & W2 -.->|"leituras (failover)"| B1 & B2 & B3

    subgraph Blockchain
        B1[(blockchain1<br/>coordenador)]
        B2[(blockchain2<br/>réplica)]
        B3[(blockchain3<br/>réplica)]
    end

    B1 -->|"POST /api/replicate"| B2 & B3
    B2 & B3 -.->|"GET /api/chain<br/>(recuperação)"| B1
```

| Serviço | Pasta | Porta | Papel |
|---------|-------|-------|-------|
| `haproxy` | `haproxy/` | **8080** (host) → 80, **8404** stats | Entrada única: `/api/*` → web1/web2 (Round Robin); o resto → frontend |
| `frontend` | `frontend/` | 80 (interno) | Interface estática (Nginx) |
| `web1`, `web2` | `web-app/` | 8080 (interno) | Regras de negócio, sem estado: tudo vem da blockchain |
| `blockchain1` | `blockchain-node/` | 8081 (interno) | Nó **coordenador**: único que aceita escritas |
| `blockchain2`, `blockchain3` | `blockchain-node/` | 8081 (interno) | Réplicas |

- Cada nó tem o próprio volume nomeado (`cluster-blockchain_blockchainN-data`) com o arquivo `chain.json`.
- Toda a comunicação entre componentes é REST/HTTP.
- O navegador fala só com o HAProxy, então página e API ficam na mesma origem e não há CORS.
- O contêiner `frontend` é um componente extra em relação aos 6 do enunciado. Ele só serve os arquivos estáticos.

---

## Como executar

### Pré-requisitos

- Docker com o plugin Compose (`docker compose version`)
- Portas **8080** e **8404** livres
- Para os scripts: `bash`, `curl` e `python3`

> **Docker instalado via snap (Ubuntu):** se aparecer `permission denied … docker.sock`, use `sudo` antes dos comandos ou adicione seu usuário ao grupo `docker`:
> `sudo addgroup --system docker && sudo adduser $USER docker && sudo snap disable docker && sudo snap enable docker`, e depois encerre a sessão e entre de novo.

### Subir o cluster

```bash
docker compose up --build -d --wait
```

| Endereço | O quê |
|----------|-------|
| http://localhost:8080 | Interface |
| http://localhost:8080/api/imoveis | API (via HAProxy) |
| http://localhost:8404/stats | Estatísticas do HAProxy (web1/web2 UP/DOWN) |

Para subir do zero e conferir tudo automaticamente (os volumes são apagados):

```bash
./scripts/validar-compose.sh            # ou --manter para não apagar os volumes
```

### Parar

```bash
docker compose stop        # para os contêineres, mantendo-os
docker compose down        # remove os contêineres e libera as portas; os volumes (dados) ficam
docker compose down -v     # remove também os volumes: apaga a blockchain
```

---

## Interface

Página única com abas:

| Aba | Requisito |
|-----|-----------|
| Cadastro | RF01 |
| Imóveis (lista com o proprietário atual e atalhos para transferir e ver o histórico) | RF02 |
| Transferência | RF03 |
| Histórico (linha do tempo dos proprietários) | RF04 |
| Blockchain (blocos com dados, `previousHash` e `hash`) | RF05 |
| Integridade (resultado da validação em cada nó) | RF06 |
| Nós (disponibilidade, papel, altura e último hash; atualização automática opcional) | RF08 |

O **banner do topo** mostra "Requisição atendida pelo servidor WEB-0X" e o **rodapé** lista as últimas requisições com a instância que atendeu cada uma (RF07). A interface mostra mensagens específicas para *escrita bloqueada*, *nenhum nó disponível* e *nenhuma instância web disponível*.

Cada aba tem endereço próprio (`/#nos`, `/#blockchain`…), útil durante a apresentação.

---

## API

### Aplicação web (via HAProxy em `http://localhost:8080`)

Toda resposta traz o header `X-Server-Name` e o campo `"servidor"` com a instância que atendeu (RF07).

| Método | Rota | Descrição | Respostas |
|--------|------|-----------|-----------|
| `POST` | `/api/imoveis` | Cadastra um imóvel. Corpo: `{id, endereco, proprietario}`. Gera um bloco `CADASTRO` (RF01) | 201 · 400 campos obrigatórios · 409 ID já existe · 503 escrita bloqueada |
| `GET` | `/api/imoveis` | Imóveis com o proprietário atual (RF02) | 200 · 503 nenhum nó |
| `POST` | `/api/imoveis/{id}/transferencias` | Transfere a propriedade. Corpo: `{novoProprietario}`. Gera um bloco `TRANSFERENCIA` (RF03) | 201 · 404 · 409 mesmo proprietário · 503 |
| `GET` | `/api/imoveis/{id}/historico` | Blocos do imóvel em ordem cronológica (RF04) | 200 · 404 |
| `GET` | `/api/blockchain` | Cadeia completa com dados e hashes (RF05) | 200 · 503 |
| `GET` | `/api/blockchain/integridade` | Validação da cadeia em cada nó disponível (RF06) | 200 · 503 |
| `GET` | `/api/nos` | Situação dos 3 nós (RF08) | 200 |
| `GET` | `/actuator/health` | Health check usado pelo HAProxy | 200 |

Exemplo:

```bash
curl -X POST localhost:8080/api/imoveis -H 'Content-Type: application/json' \
     -d '{"id":"IMV-001","endereco":"Rua das Flores, 100","proprietario":"Maria"}'
```

```json
{
  "servidor": "WEB-01",
  "imovel": { "id": "IMV-001", "endereco": "Rua das Flores, 100", "proprietario": "Maria", "...": "..." },
  "bloco": { "index": 1, "timestamp": "2026-11-28T13:00:00.123Z", "data": { "operacao": "CADASTRO", "...": "..." },
             "previousHash": "bc82c6…", "hash": "3e9961…" },
  "confirmacoes": 3,
  "confirmadoPor": ["blockchain2", "blockchain3"]
}
```

### Nó da blockchain (rede interna, porta 8081)

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/api/chain` | Cadeia confirmada (lida do disco) |
| `GET` | `/api/chain/validate` | `{valid, invalidBlockIndex, reason}` |
| `GET` | `/api/status` | `{nodeId, role, height, lastHash, valid}` |
| `POST` | `/api/blocks` | Novo bloco. Só no coordenador; numa réplica responde 409 |
| `POST` | `/api/replicate` | Recebe um bloco do coordenador. Só nas réplicas |

---

## Como funciona

### Blocos e hashes

```json
{
  "index": 2,
  "timestamp": "2026-11-28T13:05:10.482Z",
  "data": { "operacao": "TRANSFERENCIA", "imovelId": "IMV-001", "endereco": "Rua das Flores, 100",
            "proprietario": "João", "proprietarioAnterior": "Maria" },
  "previousHash": "3e9961…",
  "hash": "a41f0c…"
}
```

- `hash` = **SHA-256** de uma representação determinística do bloco: JSON canônico com as chaves em ordem alfabética, sem espaços, sem campos nulos, datas em ISO-8601 UTC e **sem o próprio campo `hash`**.
- Cada bloco guarda o `previousHash` do anterior, formando a cadeia.
- O **bloco gênese** é fixo (índice 0, `2026-01-01T00:00:00Z`, `data: null`, `previousHash` = 64 zeros) e idêntico em todos os nós.
- A data e a hora do registro são o `timestamp` do bloco, definido pelo coordenador.

### Escrita e confirmação por maioria (RD04/RD05)

```mermaid
sequenceDiagram
    participant W as web1/web2
    participant C as blockchain1 (coordenador)
    participant R2 as blockchain2
    participant R3 as blockchain3
    W->>C: POST /api/blocks
    Note over C: lock (uma escrita por vez)<br/>monta o bloco candidato
    par réplicas em paralelo
        C->>R2: POST /api/replicate
        C->>R3: POST /api/replicate
    end
    R2-->>C: confirmado
    R3--xC: (fora do ar / timeout)
    Note over C: ≥ 1 réplica confirmou → grava no disco
    C-->>W: 201 (confirmações: 2)
```

- Se **nenhuma** réplica confirmar, o candidato é descartado, nunca aparece em `GET /api/chain` e a escrita é bloqueada (**503**).
- Com o coordenador fora do ar, as escritas também ficam bloqueadas: só ele escreve.
- As regras de negócio (ID único, novo proprietário diferente do atual) ficam na aplicação web, que projeta o estado dos imóveis a partir da cadeia: o estado atual de cada imóvel é o último bloco do seu `imovelId`.

### Leituras com failover (RD03/RD08)

As instâncias web não guardam nada localmente. Cada leitura busca a cadeia no coordenador e, se ele falhar (timeout, conexão recusada ou 5xx), tenta as réplicas em ordem. Sem nenhum nó disponível, a consulta responde 503.

### Recuperação de nós (RD06)

- Ao iniciar, cada réplica baixa a cadeia completa do coordenador, **valida** e substitui a sua se a recebida for válida e diferente.
- A mesma sincronização roda **a cada 10 s**, cobrindo o retorno do coordenador.
- Uma réplica que recebe um bloco que não encaixa na sua cadeia (porque estava atrasada) sincroniza antes de aceitá-lo.
- A réplica nunca copia uma cadeia inválida.

### Integridade (RF06)

Cada nó valida a própria cadeia lendo o `chain.json` **do disco**. A validação confere:

- se o hash de cada bloco bate com o conteúdo;
- se o `previousHash` bate com o bloco anterior;
- se os índices são sequenciais;
- se o gênese é o esperado.

Uma alteração manual sem recalcular os hashes é detectada, e a resposta indica o bloco e o motivo.

### Persistência (RD07)

Cada nó grava o `chain.json` no próprio volume nomeado, de forma atômica (arquivo temporário + `move`). `docker compose down` + `up` preserva os dados.

### Balanceamento e alta disponibilidade (RD01/RD02)

O HAProxy usa `balance roundrobin` e `option http-server-close`: cada requisição é balanceada de novo, e a alternância fica visível mesmo com keep-alive. A configuração também inclui:

- health check em `/actuator/health` a cada 1 s (`fall 2`, `rise 2`);
- `retries` + `redispatch`;
- repetição de GETs quando uma instância cai no meio da requisição. POSTs nunca são repetidos, para não gerar o mesmo bloco duas vezes;
- `Cache-Control: no-store` nas respostas da API;
- resposta 503 em JSON quando nenhuma instância está no ar.

---

## Requisitos atendidos

| Requisito | Onde |
|-----------|------|
| RF01 Cadastro | `POST /api/imoveis` · aba Cadastro |
| RF02 Listagem | `GET /api/imoveis` · aba Imóveis |
| RF03 Transferência | `POST /api/imoveis/{id}/transferencias` · aba Transferência |
| RF04 Histórico | `GET /api/imoveis/{id}/historico` · aba Histórico |
| RF05 Blockchain | `GET /api/blockchain` · aba Blockchain |
| RF06 Integridade | `GET /api/blockchain/integridade` · aba Integridade |
| RF07 Identificação do servidor | header `X-Server-Name` + campo `servidor` · banner e rodapé |
| RF08 Monitoramento | `GET /api/nos` · aba Nós |
| RD01 Balanceamento | `haproxy/haproxy.cfg`: `balance roundrobin` |
| RD02 Alta disponibilidade web | health checks + redispatch no HAProxy |
| RD03 Comunicação REST | `BlockchainClient` (web → nós), `HttpPeerClient` (nó → nó) |
| RD04 Replicação | `BlockWriteService` (coordenador fixo) + `ReplicaService` |
| RD05 Confirmação por maioria | coordenador + ≥ 1 réplica, senão 503 |
| RD06 Recuperação | sincronização na inicialização e a cada 10 s (`ReplicaSyncScheduler`) |
| RD07 Persistência | `chain.json` em volumes nomeados independentes |
| RD08 Web sem estado | a projeção dos imóveis é recalculada da cadeia a cada requisição |

---

## Testes

### Testes automatizados (unitários e de integração)

```bash
mvn test                       # os dois módulos Java
mvn -pl web-app test           # só a aplicação web
mvn -pl blockchain-node test   # só o nó
```

Requer JDK 21 ou superior.

### Cenários obrigatórios (T01–T10)

Um script por cenário em [`scripts/`](scripts/). Cada script executa os passos com `docker compose`, mostra as respostas e confere o resultado esperado (✔/✘):

```bash
./scripts/todos.sh              # todos, com pausas entre os passos
./scripts/todos.sh 4 10         # só T04 e T10
PAUSA=0 ./scripts/todos.sh      # sem pausas
```

| ID | Cenário | Script |
|----|---------|--------|
| T01 | Cadastrar um imóvel | `t01-cadastro.sh` |
| T02 | Transferir a propriedade | `t02-transferencia.sh` |
| T03 | Sucessivas requisições (balanceamento) | `t03-balanceamento.sh` |
| T04 | Desligar uma instância web | `t04-web-fora.sh` |
| T05 | Desligar um nó não coordenador | `t05-replica-fora.sh` |
| T06 | Manter apenas um nó disponível | `t06-um-no.sh` |
| T07 | Restaurar um nó desatualizado | `t07-recuperacao.sh` |
| T08 | Alterar um bloco sem recalcular os hashes | `t08-adulteracao.sh` |
| T09 | Reiniciar os contêineres | `t09-reinicio.sh` |
| T10 | Desligar o coordenador | `t10-coordenador-fora.sh` |

Detalhes, variações (`NO=`, `ALVO=`, `MODO=`…) e o que mostrar na tela em cada cenário estão em [`scripts/ROTEIRO.md`](scripts/ROTEIRO.md).

---

## Roteiro da apresentação

1. **Arquitetura** (2 min): o diagrama acima; 7 contêineres, coordenador fixo, volumes independentes.
2. **Subida**: `./scripts/validar-compose.sh` (ou o cluster já no ar). Abrir a interface (`:8080`) e as estatísticas (`:8404/stats`) lado a lado.
3. **Funcionalidades** (T01, T02): cadastrar e transferir pela interface ou pelos scripts; mostrar as abas Histórico e Blockchain (encadeamento dos hashes).
4. **Balanceamento** (T03): o banner alternando WEB-01/WEB-02; o laço do script.
5. **Falhas na camada web** (T04): derrubar o web1; a aplicação segue pelo WEB-02 e o stats mostra web1 DOWN.
6. **Falhas na blockchain** (T05, T06, T10): réplica fora (escritas seguem com maioria); só um nó (escrita bloqueada); coordenador fora (leituras por failover, escritas bloqueadas). Mostrar a aba Nós.
7. **Recuperação** (T07): réplica volta desatualizada e se sincroniza; alturas iguais na aba Nós.
8. **Integridade** (T08): adulterar o `chain.json` no volume; a aba Integridade aponta o bloco e o motivo.
9. **Persistência** (T09): `down` + `up` e os dados continuam lá.
10. **Fechamento**: tabela de requisitos atendidos.

---

## Estrutura do repositório

```
.
├── docker-compose.yml        # 7 serviços, rede e volumes
├── pom.xml                   # POM pai (Maven multi-módulo)
├── blockchain-node/          # nó da blockchain (Spring Boot)
│   └── src/main/java/.../blockchain/
│       ├── model/            # Block, BlockData, GenesisBlock
│       ├── service/          # hash, validação, escrita, replicação, sincronização
│       ├── repository/       # ChainRepository (chain.json)
│       ├── client/           # chamadas HTTP entre nós
│       └── web/              # controllers REST
├── web-app/                  # aplicação web (Spring Boot)
│   └── src/main/java/.../web/
│       ├── blockchain/       # BlockchainClient (failover de leitura, escrita no coordenador)
│       ├── imovel/           # regras RF01–RF04 e projeção dos imóveis
│       ├── cluster/          # RF05, RF06, RF08
│       └── api/              # identificação do servidor (RF07) e tratamento de erros
├── frontend/                 # index.html, styles.css, app.js + Nginx
├── haproxy/haproxy.cfg
└── scripts/                  # validação do compose, cenários T01–T10 e roteiro
```

---

## Configuração

Variáveis de ambiente (já definidas no `docker-compose.yml`):

| Serviço | Variável | Exemplo | Descrição |
|---------|----------|---------|-----------|
| nó | `NODE_ID` | `blockchain2` | identificação do nó |
| nó | `NODE_ROLE` | `COORDINATOR` / `REPLICA` | papel |
| nó | `COORDINATOR_URL` | `http://blockchain1:8081` | coordenador |
| nó | `PEERS` | `http://blockchain1:8081,…` | demais nós |
| nó | `DATA_DIR` | `/data` | pasta do `chain.json` (volume) |
| nó | `SYNC_INTERVAL_MS` | `10000` | intervalo da sincronização das réplicas |
| web | `SERVER_NAME` | `WEB-01` | nome exibido (RF07) |
| web | `COORDINATOR_URL` | `http://blockchain1:8081` | destino das escritas |
| web | `BLOCKCHAIN_NODES` | `http://blockchain1:8081,…` | ordem de leitura (failover) |
| ambos | `HTTP_TIMEOUT_MS` | `2000` | timeout das chamadas HTTP |

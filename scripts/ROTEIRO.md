# Roteiro dos cenários de teste (seção 9)

Cada cenário tem um script em `scripts/` que executa os passos, mostra o que acontece e confere o resultado esperado (✔/✘). Os scripts:

- pausam entre os passos quando rodam num terminal (`PAUSA=0` desliga as pausas);
- religam no começo o que estiver parado, então podem rodar em qualquer ordem;
- deixam o cluster completo no final.

## Preparação

```bash
./scripts/validar-compose.sh      # sobe do zero (apaga os volumes) e confere o cluster
```

Deixe abertos no navegador:

- `http://localhost:8080`: a interface. O banner no topo e o rodapé mostram a instância que atendeu cada requisição.
- `http://localhost:8404/stats`: as estatísticas do HAProxy, com web1 e web2 UP/DOWN.

Para rodar tudo de uma vez: `./scripts/todos.sh`. Para rodar só alguns: `./scripts/todos.sh 4 10`.

## Cenários

| ID | Script | O que acontece | O que mostrar |
|----|--------|----------------|---------------|
| T01 | `t01-cadastro.sh` | Cadastro gera um bloco `CADASTRO`. O coordenador replica o bloco e só grava depois que a maioria confirma. | aba Cadastro (bloco e confirmações), aba Blockchain, aba Nós (alturas iguais) |
| T02 | `t02-transferencia.sh` | Duas transferências geram dois blocos `TRANSFERENCIA`. Transferir para o dono atual é recusado. | aba Histórico: Maria → João → Ana |
| T03 | `t03-balanceamento.sh` | 10 requisições seguidas alternam WEB-01 e WEB-02 (Round Robin). | banner e rodapé da interface, página de stats |
| T04 | `t04-web-fora.sh` | `docker compose stop web1`: tudo segue funcionando pelo WEB-02. No final, `start` e o rodízio volta. | stats: web1 DOWN; banner sempre WEB-02 |
| T05 | `t05-replica-fora.sh` | `stop blockchain3`: leituras e escritas continuam, porque coordenador + blockchain2 formam a maioria. | aba Nós; cadastro mostra "confirmado por 2 nós" |
| T06 | `t06-um-no.sh` | `stop blockchain2 blockchain3`: o coordenador sozinho não tem maioria, então a escrita é bloqueada (503) e o bloco é descartado. As leituras continuam. | aba Cadastro: "Escrita bloqueada"; aba Nós |
| T07 | `t07-recuperacao.sh` | `stop blockchain3`, gravar 2 blocos, `start blockchain3`: na inicialização a réplica baixa a cadeia do coordenador, valida e substitui a sua. | aba Nós: alturas iguais de novo |
| T08 | `t08-adulteracao.sh` | Troca o proprietário de um bloco no `chain.json` do volume sem recalcular o hash. A validação acusa o bloco e o motivo. | aba Integridade (Verificar), aba Blockchain |
| T09 | `t09-reinicio.sh` | `docker compose down` + `up`: os volumes nomeados preservam as cadeias. Mesma altura, mesmo hash, mesmos imóveis. | abas Imóveis e Blockchain antes e depois |
| T10 | `t10-coordenador-fora.sh` | `stop blockchain1`: as leituras fazem failover para as réplicas e as escritas ficam bloqueadas, porque só o coordenador escreve. | aba Nós (aviso), aba Blockchain ("lido de blockchain2"), Cadastro bloqueado |

### Variações úteis

- `WEB=web2 ./scripts/t04-web-fora.sh`: derruba a outra instância web.
- `NO=blockchain2 ./scripts/t05-replica-fora.sh` (vale também para o `t07`): usa outra réplica.
- `ALVO=blockchain2 ./scripts/t08-adulteracao.sh`: adultera uma réplica, em vez do coordenador. A violação é detectada e, em até ~10 s, a réplica se corrige sozinha sincronizando com o coordenador. Clique em Verificar logo depois do passo de adulteração.
- `BLOCO=3 ./scripts/t08-adulteracao.sh`: escolhe o bloco adulterado.
- `MODO=restart ./scripts/t09-reinicio.sh`: usa `docker compose restart` em vez de `down` + `up`.

### Sobre o T08 (padrão: coordenador)

Adulterar o coordenador é o cenário mais estável para a apresentação. A violação não some sozinha, porque as réplicas validam a cadeia recebida e se recusam a copiar uma cadeia inválida. Enquanto isso, o coordenador recusa novas escritas. O script guarda o `chain.json` original e o restaura no final, inclusive se for interrompido com Ctrl+C.

Para fazer manualmente:

```bash
docker compose exec -T blockchain1 cat /data/chain.json | cat > chain.json  # copia do volume
# editar um campo de "data" de algum bloco, sem mexer em "hash"
cat chain.json | docker compose exec -T blockchain1 sh -c 'cat > /data/chain.json'  # devolve ao volume
```

Use `exec` com pipes (`|`), e não `docker compose cp` nem `>`/`<` direto no comando `docker`. O Docker instalado via snap roda confinado: não enxerga o `/tmp` do host e, quando a saída é redirecionada direto para um arquivo, ela vai para `/dev/null` sem nenhum aviso.

## Variáveis de ambiente

| Variável | Padrão | Uso |
|----------|--------|-----|
| `URL` | `http://localhost:8080` | entrada do cluster (HAProxy) |
| `PAUSA` | `1` num terminal interativo | `0` roda sem pausas |
| `TIMEOUT` | `90` | espera máxima, em segundos, por mudanças de estado |

#!/usr/bin/env bash
# T09 — Reiniciar os contêineres → dados confirmados preservados.
#
#   MODO=down (padrão)  docker compose down + up: contêineres recriados, volumes mantidos
#   MODO=restart        docker compose restart
source "$(dirname "$0")/lib.sh"
cenario T09 "Reiniciar os contêineres" "Dados confirmados preservados."
garante_cluster_completo
MODO=${MODO:-down}

passo "Gravando um imóvel de referência e anotando o estado"
ID=$(novo_id T09)
cadastra "$ID" "Rua Persistente, 9" "Beatriz Rocha"
mostra_req POST /api/imoveis "bloco #$(json "d['bloco']['index']")"
aguarda "nós sincronizados" nos_sincronizados
antes=$(nos)
mostra_nos
req GET /api/imoveis
qtd_antes=$(json "len(d['imoveis'])")
info "$qtd_antes imóveis cadastrados"
pausa

if [[ "$MODO" == restart ]]; then
    passo "Reiniciando todos os contêineres"
    executa docker compose restart
else
    passo "Derrubando todos os contêineres (os volumes nomeados são mantidos)"
    executa docker compose down
    executa docker volume ls --filter name=cluster-blockchain
    pausa
    passo "Subindo de novo"
    executa docker compose up -d --wait
fi
aguarda "WEB-01 e WEB-02 atendendo" web_alternando
aguarda "nós sincronizados" nos_sincronizados
pausa

passo "Comparando com o estado anterior"
depois=$(nos)
mostra_nos
confere "mesma altura e mesmo último hash em todos os nós" test "$antes" = "$depois"
req GET /api/imoveis
confere "imóvel $ID preservado" grep -q "\"$ID\"" <<<"$BODY"
confere "mesma quantidade de imóveis ($qtd_antes)" test "$(json "len(d['imoveis'])")" = "$qtd_antes"
req GET /api/blockchain/integridade
confere "cadeia íntegra após o reinício" test "$(json "d['valida']")" = True
tela "aba Imóveis e aba Blockchain com os mesmos dados de antes"

resultado T09

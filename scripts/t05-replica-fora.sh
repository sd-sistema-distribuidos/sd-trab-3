#!/usr/bin/env bash
# T05 — Desligar um nó não coordenador → consultas e escritas continuam disponíveis.
source "$(dirname "$0")/lib.sh"
cenario T05 "Desligar um nó não coordenador" "Consultas e escritas continuam disponíveis."
garante_cluster_completo
NO=${NO:-blockchain3}

passo "Desligando a réplica $NO"
executa docker compose stop "$NO"
aguarda "$NO indisponível" no_indisponivel "$NO"
mostra_nos
tela "aba Nós: $NO indisponível"
pausa

passo "Consultas continuam disponíveis"
req GET /api/imoveis
mostra_req GET /api/imoveis
confere "listagem disponível (200)" test "$STATUS" = 200
req GET /api/blockchain
mostra_req GET /api/blockchain "lido de $(json "d['no']")"
confere "blockchain disponível (200)" test "$STATUS" = 200
pausa

passo "Escritas continuam disponíveis (coordenador + 1 réplica = maioria)"
ID=$(novo_id T05)
cadastra "$ID" "Rua da Réplica, 5" "Paula Souza"
mostra_req POST /api/imoveis "bloco #$(json "d['bloco']['index']") confirmado por $(json "d['confirmacoes']") nós ($(json "', '.join(d['confirmadoPor'])") + coordenador)"
confere "cadastro aceito (201)" test "$STATUS" = 201
confere "confirmado por coordenador + 1 réplica" test "$(json "d['confirmacoes']")" = 2
pausa

passo "Religando $NO (ele se sincroniza sozinho com o coordenador)"
executa docker compose start "$NO"
aguarda "nós sincronizados" nos_sincronizados
mostra_nos

resultado T05

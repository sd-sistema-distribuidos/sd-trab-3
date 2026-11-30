#!/usr/bin/env bash
# T06 — Manter apenas um nó disponível → novas escritas são bloqueadas.
source "$(dirname "$0")/lib.sh"
cenario T06 "Manter apenas um nó disponível" "Novas escritas são bloqueadas."
garante_cluster_completo

passo "Desligando as duas réplicas (só o coordenador blockchain1 fica no ar)"
executa docker compose stop blockchain2 blockchain3
aguarda "réplicas indisponíveis" eval 'no_indisponivel blockchain2 && no_indisponivel blockchain3'
mostra_nos
antes=$(altura_coordenador)
tela "aba Nós: 1 de 3 nós disponíveis"
pausa

passo "Tentando cadastrar: o coordenador não obtém confirmação da maioria"
ID=$(novo_id T06)
cadastra "$ID" "Rua Isolada, 6" "Pedro Alves"
mostra_req POST /api/imoveis "$(erro_api)"
confere "escrita bloqueada (503)" test "$STATUS" = 503
confere "mensagem de escrita bloqueada" grep -qi "escrita bloqueada" <<<"$BODY"
confere "bloco não confirmado não entrou na cadeia (altura continua $antes)" test "$(altura_coordenador)" = "$antes"
req GET /api/imoveis
confere "imóvel $ID não foi cadastrado" eval '! grep -q "\"$ID\"" <<<"$BODY"'
tela "aba Cadastro: tentar cadastrar mostra \"Escrita bloqueada\""
pausa

passo "Consultas continuam disponíveis no nó restante"
req GET /api/imoveis
mostra_req GET /api/imoveis
confere "listagem disponível (200)" test "$STATUS" = 200
pausa

passo "Religando as réplicas"
executa docker compose start blockchain2 blockchain3
# Espera as réplicas terminarem de subir (health check) e a sincronização se
# manter estável, para o cenário seguinte começar com o cluster completo.
aguarda "réplicas saudáveis" saudaveis blockchain2 blockchain3
aguarda "nós sincronizados e estáveis" nos_estaveis
mostra_nos

resultado T06

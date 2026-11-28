#!/usr/bin/env bash
# T10 — Desligar o coordenador → consultas disponíveis e escritas bloqueadas.
source "$(dirname "$0")/lib.sh"
cenario T10 "Desligar o coordenador" "Consultas disponíveis e escritas bloqueadas."
garante_cluster_completo

req GET /api/nos
COORD_URL=$(json "next(n['url'] for n in d['nos'] if n['coordenador'])")

passo "Desligando o coordenador blockchain1"
executa docker compose stop blockchain1
aguarda "blockchain1 indisponível" no_indisponivel blockchain1
mostra_nos
tela "aba Nós: coordenador indisponível e aviso de escritas bloqueadas"
pausa

passo "Consultas continuam disponíveis (failover de leitura para as réplicas)"
req GET /api/imoveis
mostra_req GET /api/imoveis
confere "listagem disponível (200)" test "$STATUS" = 200
req GET /api/blockchain
mostra_req GET /api/blockchain "lido de $(json "d['no']")"
LIDO_DE=$(json "d['no']")
confere "blockchain lida de uma réplica ($LIDO_DE)" eval '[[ "$STATUS" == 200 && -n "$LIDO_DE" && "$LIDO_DE" != "$COORD_URL" ]]'
pausa

passo "Escritas são bloqueadas (só o coordenador escreve)"
cadastra "$(novo_id T10)" "Rua Sem Coordenador, 10" "Rafael Dias"
mostra_req POST /api/imoveis "$(erro_api)"
confere "escrita bloqueada (503)" test "$STATUS" = 503
confere "mensagem de escrita bloqueada" grep -qi "escrita bloqueada" <<<"$BODY"
tela "aba Cadastro: tentar cadastrar mostra \"Escrita bloqueada\"; abas Imóveis e Blockchain continuam funcionando"
pausa

passo "Religando o coordenador"
executa docker compose start blockchain1
aguarda "nós sincronizados" nos_sincronizados
mostra_nos

resultado T10

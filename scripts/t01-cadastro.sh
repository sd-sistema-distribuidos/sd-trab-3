#!/usr/bin/env bash
# T01 — Cadastrar um imóvel → novo bloco confirmado.
source "$(dirname "$0")/lib.sh"
cenario T01 "Cadastrar um imóvel" "Novo bloco confirmado."
garante_cluster_completo

passo "Estado inicial dos nós"
mostra_nos
antes=$(altura_coordenador)
pausa

passo "Cadastrando um imóvel (POST /api/imoveis)"
ID=$(novo_id T01)
cadastra "$ID" "Rua das Flores, 100 - Fortaleza/CE" "Maria da Silva"
mostra_req POST /api/imoveis
info "bloco #$(json "d['bloco']['index']") · $(json "d['bloco']['data']['operacao']") · registrado em $(json "d['bloco']['timestamp']")"
info "hash $(json "d['bloco']['hash']")"
info "confirmado por $(json "d['confirmacoes']") nós: coordenador + $(json "', '.join(d['confirmadoPor'])")"
confere "cadastro aceito (201)" test "$STATUS" = 201
confere "bloco confirmado pela maioria (≥ 2 nós)" test "$(json "d['confirmacoes']")" -ge 2
bloco=$(json "d['bloco']['index']")
tela "aba Cadastro (mensagem de sucesso) e aba Blockchain (novo bloco no topo)"
pausa

passo "O bloco foi replicado: todos os nós com a nova altura"
aguarda "nós sincronizados" nos_sincronizados
mostra_nos
confere "altura passou de $antes para $bloco" test "$(altura_coordenador)" = "$bloco"
req GET /api/imoveis
confere "imóvel $ID aparece na listagem" grep -q "\"$ID\"" <<<"$BODY"
tela "aba Imóveis e aba Nós"

resultado T01

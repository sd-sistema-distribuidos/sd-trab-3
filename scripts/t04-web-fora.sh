#!/usr/bin/env bash
# T04 — Desligar uma instância web → aplicação permanece disponível.
source "$(dirname "$0")/lib.sh"
cenario T04 "Desligar uma instância web" "Aplicação permanece disponível."
garante_cluster_completo
WEB=${WEB:-web1}
OUTRA=$([[ "$WEB" == web1 ]] && echo WEB-02 || echo WEB-01)

passo "Desligando $WEB"
executa docker compose stop "$WEB"
pausa

passo "Leituras e escrita continuam funcionando, atendidas por $OUTRA"
falhas=0 servidores=""
for i in 1 2 3 4 5 6; do
    req GET /api/imoveis
    mostra_req GET /api/imoveis
    [[ "$STATUS" == 200 ]] || falhas=$((falhas + 1))
    servidores+="$SERVIDOR "
done
ID=$(novo_id T04)
cadastra "$ID" "Rua Sem Saída, 4" "Carlos Lima"
mostra_req POST /api/imoveis "bloco #$(json "d['bloco']['index']")"
confere "nenhuma requisição falhou" test "$falhas" = 0
confere "cadastro com uma instância web fora (201)" test "$STATUS" = 201
confere "todas atendidas por $OUTRA" test "$(tr ' ' '\n' <<<"$servidores" | sort -u | tr -d '\n')" = "$OUTRA"
tela "o banner mostra sempre $OUTRA; em :8404/stats o $WEB aparece DOWN"
pausa

passo "Religando $WEB"
executa docker compose start "$WEB"
aguarda "WEB-01 e WEB-02 atendendo de novo" web_alternando
confere "balanceamento restabelecido" web_alternando

resultado T04

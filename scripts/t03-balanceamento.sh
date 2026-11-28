#!/usr/bin/env bash
# T03 — Realizar sucessivas requisições → balanceamento entre as instâncias web.
source "$(dirname "$0")/lib.sh"
cenario T03 "Realizar sucessivas requisições" "Balanceamento entre as instâncias web."
garante_cluster_completo
N=${N:-10}

passo "$N requisições seguidas a GET /api/imoveis pelo HAProxy"
declare -A cont=()
seq_servidores=""
for i in $(seq 1 "$N"); do
    req GET /api/imoveis
    printf '  #%-2d → %s  Requisição atendida pelo servidor %s\n' "$i" "$STATUS" "$SERVIDOR"
    cont[$SERVIDOR]=$(( ${cont[$SERVIDOR]:-0} + 1 ))
    seq_servidores+="$SERVIDOR "
done
pausa

passo "Distribuição"
for s in "${!cont[@]}"; do info "$s: ${cont[$s]} requisições"; done
confere "as duas instâncias atenderam" test "${#cont[@]}" = 2
alternou=1
prev=""
for s in $seq_servidores; do [[ "$s" == "$prev" ]] && alternou=0; prev=$s; done
confere "alternância Round Robin (nenhuma instância atendeu duas vezes seguidas)" test "$alternou" = 1
tela "banner \"Requisição atendida pelo servidor…\" e rodapé de requisições; estatísticas em http://localhost:8404/stats"

resultado T03

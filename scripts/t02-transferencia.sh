#!/usr/bin/env bash
# T02 — Transferir a propriedade de um imóvel → histórico preservado.
source "$(dirname "$0")/lib.sh"
cenario T02 "Transferir a propriedade de um imóvel" "Histórico preservado."
garante_cluster_completo

passo "Cadastrando o imóvel de Maria"
ID=$(novo_id T02)
cadastra "$ID" "Av. Beira Mar, 2500 - Fortaleza/CE" "Maria da Silva"
mostra_req POST /api/imoveis "bloco #$(json "d['bloco']['index']")"
confere "cadastro aceito (201)" test "$STATUS" = 201
pausa

passo "Transferindo: Maria → João → Ana (POST /api/imoveis/$ID/transferencias)"
for novo in "João Pereira" "Ana Costa"; do
    transfere "$ID" "$novo"
    mostra_req POST "/api/imoveis/$ID/transferencias" \
        "bloco #$(json "d['bloco']['index']"): $(json "d['bloco']['data']['proprietarioAnterior']") → $(json "d['imovel']['proprietario']")"
    confere "transferência para $novo aceita (201)" test "$STATUS" = 201
done
pausa

passo "Regras de negócio: transferir para o próprio dono é recusado"
transfere "$ID" "Ana Costa"
mostra_req POST "/api/imoveis/$ID/transferencias" "$(erro_api)"
confere "transferência para o proprietário atual recusada (409)" test "$STATUS" = 409
pausa

passo "Histórico (GET /api/imoveis/$ID/historico)"
req GET "/api/imoveis/$ID/historico"
json "'\n'.join(f\"  bloco #{r['bloco']:<3} {r['operacao']:<14} {(r.get('proprietarioAnterior') + ' → ') if r.get('proprietarioAnterior') else ''}{r['proprietario']}\" for r in d['registros'])"
confere "3 registros preservados (cadastro + 2 transferências)" test "$(json "len(d['registros'])")" = 3
confere "ordem cronológica Maria → João → Ana" \
    test "$(json "','.join(r['proprietario'] for r in d['registros'])")" = "Maria da Silva,João Pereira,Ana Costa"
confere "proprietário atual é Ana Costa" test "$(json "d['proprietarioAtual']")" = "Ana Costa"
tela "aba Histórico com o ID $ID"

resultado T02

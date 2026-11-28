#!/usr/bin/env bash
# T08 — Alterar manualmente o conteúdo de um bloco, sem recalcular os hashes
#       → violação de integridade detectada.
#
#   ALVO=blockchain1 (padrão)  adultera o coordenador: a violação persiste, as
#                              réplicas recusam a cadeia inválida e as escritas
#                              ficam bloqueadas. O arquivo original é restaurado
#                              no final (inclusive se o script for interrompido).
#   ALVO=blockchain2|3         adultera uma réplica: a violação é detectada e, em
#                              até ~10 s, a réplica se corrige sozinha sincronizando
#                              com o coordenador.
#   BLOCO=1                    índice do bloco alterado.
source "$(dirname "$0")/lib.sh"
cenario T08 "Alterar manualmente o conteúdo de um bloco, sem recalcular os hashes" \
    "Violação de integridade detectada."
garante_cluster_completo
ALVO=${ALVO:-blockchain1}
BLOCO=${BLOCO:-1}
TMP=$(mktemp -d)
RESTAURAR=0

restaura() {
    if [[ "$RESTAURAR" == 1 ]]; then
        passo "Restaurando o chain.json original de $ALVO"
        executa docker compose cp "$TMP/original.json" "$ALVO:/data/chain.json"
        RESTAURAR=0
    fi
}
trap 'restaura; rm -rf "$TMP"' EXIT

if (( $(altura_coordenador) < BLOCO )); then
    passo "Preparação: gravando blocos até o índice $BLOCO"
    while (( $(altura_coordenador) < BLOCO )); do
        cadastra "$(novo_id T08)" "Rua da Prova, 8" "Titular Legítimo"
        sleep 1
    done
    aguarda "nós sincronizados" nos_sincronizados
fi

passo "Copiando o chain.json do volume de $ALVO"
executa docker compose cp "$ALVO:/data/chain.json" "$TMP/original.json" || exit 1
pausa

passo "Alterando o proprietário do bloco #$BLOCO SEM recalcular o hash"
python3 - "$TMP/original.json" "$TMP/adulterado.json" "$BLOCO" <<'PY'
import json, sys
origem, destino, idx = sys.argv[1], sys.argv[2], int(sys.argv[3])
cadeia = json.load(open(origem))
bloco = cadeia[idx]
antes = bloco["data"]["proprietario"]
bloco["data"]["proprietario"] = "Fraudador"
json.dump(cadeia, open(destino, "w"), indent=2, ensure_ascii=False)
print(f"  bloco #{idx}: proprietario \"{antes}\" → \"Fraudador\"")
print(f"  hash gravado no bloco (inalterado): {bloco['hash']}")
PY
executa docker compose cp "$TMP/adulterado.json" "$ALVO:/data/chain.json" || exit 1
[[ "$ALVO" == blockchain1 ]] && RESTAURAR=1
pausa

passo "Verificando a integridade (GET /api/blockchain/integridade)"
req GET /api/blockchain/integridade
mostra_req GET /api/blockchain/integridade "valida=$(json "d['valida']")"
json "'\n'.join(f\"  {n['url']:<24} {'válida' if n['valida'] else 'INVÁLIDA'}\" + (f\" — bloco #{n['blocoInvalido']}: {n['motivo']}\" if n['valida'] is False else '') for n in d['nos'] if n['disponivel'])"
confere "cadeia declarada inválida" test "$(json "d['valida']")" = False
confere "violação localizada no bloco #$BLOCO de $ALVO" \
    test "$(json "next((n['blocoInvalido'] for n in d['nos'] if n['valida'] is False), None)")" = "$BLOCO"
if [[ "$ALVO" == blockchain1 ]]; then
    tela "aba Integridade (Verificar) e aba Blockchain (proprietário \"Fraudador\" com o hash antigo)"
else
    tela "aba Integridade (Verificar) logo em seguida: a réplica se corrige em até ~10 s"
fi
pausa

if [[ "$ALVO" == blockchain1 ]]; then
    passo "Com a cadeia do coordenador inválida, novas escritas são recusadas"
    cadastra "$(novo_id T08)" "Rua Bloqueada, 8" "Ninguém"
    mostra_req POST /api/imoveis "$(erro_api)"
    confere "escrita bloqueada (503)" test "$STATUS" = 503
    info "As réplicas validam a cadeia do coordenador antes de copiá-la e mantêm a cópia íntegra."
    pausa
    restaura
else
    passo "A réplica se corrige sozinha: a sincronização periódica traz a cadeia válida do coordenador"
fi

valida_tudo() { req GET /api/blockchain/integridade; [[ "$(json "d['valida']")" == True ]]; }
aguarda "cadeia íntegra novamente" valida_tudo
confere "integridade restabelecida em todos os nós" valida_tudo

resultado T08

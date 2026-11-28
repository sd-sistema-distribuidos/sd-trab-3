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

# Lê/grava o chain.json pelo próprio contêiner (docker compose exec), sempre
# através de pipes. O Docker instalado via snap roda confinado pelo AppArmor:
# não enxerga o /tmp do host (docker compose cp falha) e, se a saída ou a entrada
# for redirecionada direto para um arquivo, recebe /dev/null em silêncio.
le_cadeia() { # le_cadeia ARQUIVO_LOCAL
    printf '  %s$ docker compose exec -T %s cat /data/chain.json | cat > %s%s\n' "$DIM" "$ALVO" "$(basename "$1")" "$FIM"
    docker compose exec -T "$ALVO" cat /data/chain.json | cat > "$1"
    [[ "${PIPESTATUS[0]}" == 0 && -s "$1" ]]
}
grava_cadeia() { # grava_cadeia ARQUIVO_LOCAL
    printf '  %s$ cat %s | docker compose exec -T %s sh -c "cat > /data/chain.json"%s\n' "$DIM" "$(basename "$1")" "$ALVO" "$FIM"
    cat "$1" | docker compose exec -T "$ALVO" sh -c 'cat > /data/chain.json.tmp && mv /data/chain.json.tmp /data/chain.json'
}

restaura() {
    if [[ "$RESTAURAR" == 1 ]]; then
        passo "Restaurando o chain.json original de $ALVO"
        grava_cadeia "$TMP/original.json" && ok "chain.json original restaurado" || erro "falha ao restaurar o chain.json"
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

passo "Lendo o chain.json do volume de $ALVO"
le_cadeia "$TMP/original.json" || { erro "não foi possível ler o chain.json de $ALVO"; exit 1; }
info "$(python3 -c 'import json,sys; print(len(json.load(open(sys.argv[1]))))' "$TMP/original.json") blocos lidos"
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
grava_cadeia "$TMP/adulterado.json" || { erro "não foi possível gravar o chain.json em $ALVO"; exit 1; }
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

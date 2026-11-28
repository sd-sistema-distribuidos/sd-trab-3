#!/usr/bin/env bash
# T07 — Restaurar um nó desatualizado → blockchain sincronizada.
source "$(dirname "$0")/lib.sh"
cenario T07 "Restaurar um nó desatualizado" "Blockchain sincronizada."
garante_cluster_completo
NO=${NO:-blockchain3}

passo "Desligando $NO"
executa docker compose stop "$NO"
aguarda "$NO indisponível" no_indisponivel "$NO"
pausa

passo "Gravando blocos enquanto $NO está fora (ele fica desatualizado)"
for i in 1 2; do
    cadastra "$(novo_id "T07-$i")" "Rua do Atraso, $i" "Proprietário $i"
    mostra_req POST /api/imoveis "bloco #$(json "d['bloco']['index']")"
    confere "cadastro $i aceito (201)" test "$STATUS" = 201
done
alvo=$(altura_coordenador)
mostra_nos
info "$NO parou antes desses blocos; a altura atual da cadeia é $alvo"
pausa

passo "Religando $NO: na inicialização ele baixa e valida a cadeia do coordenador"
executa docker compose start "$NO"
aguarda "$NO disponível" no_disponivel "$NO"
aguarda "$NO alcançar a altura $alvo" nos_sincronizados
mostra_nos
confere "todos os nós com altura $alvo e o mesmo último hash" nos_sincronizados
tela "aba Nós: as três alturas iguais"

resultado T07

#!/usr/bin/env bash
# Executa os cenários T01–T10 em sequência e mostra um resumo.
#   ./scripts/todos.sh            todos
#   ./scripts/todos.sh 4 5 10     só os cenários escolhidos
#   PAUSA=0 ./scripts/todos.sh    sem pausas (execução automática)
cd "$(dirname "$0")" || exit 1

declare -a ESCOLHIDOS=("$@")
(( ${#ESCOLHIDOS[@]} == 0 )) && ESCOLHIDOS=(1 2 3 4 5 6 7 8 9 10)

declare -a RESUMO=()
falhou=0
for n in "${ESCOLHIDOS[@]}"; do
    script=$(ls "$(printf 't%02d-' "$((10#$n))")"*.sh 2>/dev/null | head -1)
    if [[ -z "$script" ]]; then
        echo "Cenário $n não existe"; exit 2
    fi
    if ./"$script"; then
        RESUMO+=("✔ ${script%.sh}")
    else
        RESUMO+=("✘ ${script%.sh}")
        falhou=1
    fi
done

echo
echo "══════════════ Resumo ══════════════"
printf '  %s\n' "${RESUMO[@]}"
exit $falhou

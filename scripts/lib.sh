# Funções comuns aos scripts dos cenários de teste (seção 9 do enunciado).
# Uso: "source scripts/lib.sh" a partir de um script em scripts/.
#
# Variáveis de ambiente:
#   URL=http://localhost:8080   entrada do cluster (HAProxy)
#   PAUSA=1|0                   pausa entre os passos (padrão: 1 em terminal interativo)
#   TIMEOUT=90                  espera máxima, em segundos, por mudanças de estado

set -uo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.." || exit 1

URL=${URL:-http://localhost:8080}
TIMEOUT=${TIMEOUT:-90}
if [[ -z "${PAUSA:-}" ]]; then
    [[ -t 0 && -t 1 ]] && PAUSA=1 || PAUSA=0
fi
FALHAS=${FALHAS:-0}

# Os cenários usam "docker compose" para derrubar e religar serviços.
if ! docker compose ps >/dev/null 2>&1; then
    printf 'Sem acesso ao Docker: %s\n' "$(docker compose ps 2>&1 | tail -1)" >&2
    echo "Rode com sudo ou adicione seu usuário ao grupo docker." >&2
    exit 2
fi

# ------------------------------------------------------------------ saída

if [[ -t 1 ]]; then
    NEG=$'\e[1m' DIM=$'\e[2m' VERDE=$'\e[32m' VERM=$'\e[31m' AMAR=$'\e[33m' AZUL=$'\e[36m' FIM=$'\e[0m'
else
    NEG='' DIM='' VERDE='' VERM='' AMAR='' AZUL='' FIM=''
fi

# cenario "T01" "Cadastrar um imóvel" "Novo bloco confirmado."
cenario() {
    printf '\n%s══════════════════════════════════════════════════════════════════%s\n' "$AZUL" "$FIM"
    printf '%s %s — %s%s\n' "$NEG" "$1" "$2" "$FIM"
    printf ' Resultado esperado: %s\n' "$3"
    printf '%s══════════════════════════════════════════════════════════════════%s\n' "$AZUL" "$FIM"
}

passo() {
    printf '\n%s▶ %s%s\n' "$NEG" "$1" "$FIM"
}

# Dica para a apresentação: o que mostrar na interface.
tela() {
    printf '  %s🖥  Na interface: %s%s\n' "$AMAR" "$1" "$FIM"
}

info() { printf '  %s\n' "$1"; }
ok()   { printf '  %s✔ %s%s\n' "$VERDE" "$1" "$FIM"; }
erro() { printf '  %s✘ %s%s\n' "$VERM" "$1" "$FIM"; FALHAS=$((FALHAS + 1)); }

# confere "descrição" <condição...>
confere() {
    local desc=$1; shift
    if "$@"; then ok "$desc"; else erro "$desc"; fi
}

pausa() {
    if [[ "$PAUSA" == 1 ]]; then
        read -r -p "  ${DIM}⏎ Enter para continuar${FIM}" _ </dev/tty
    fi
}

# Mostra e executa um comando (ex.: docker compose stop web1).
executa() {
    printf '  %s$ %s%s\n' "$DIM" "$*" "$FIM"
    "$@" 2>&1 | sed 's/^/    /'
    return "${PIPESTATUS[0]}"
}

# Encerra o script com o resumo das verificações.
resultado() {
    echo
    if (( FALHAS == 0 )); then
        printf '%s✔ %s concluído: resultado esperado obtido.%s\n' "$VERDE" "$1" "$FIM"
    else
        printf '%s✘ %s: %d verificação(ões) falharam.%s\n' "$VERM" "$1" "$FALHAS" "$FIM"
    fi
    return $(( FALHAS > 0 ))
}

# ------------------------------------------------------------------ HTTP

# req GET /api/imoveis
# req POST /api/imoveis '{"id":"..."}'
# Preenche STATUS, BODY e SERVIDOR (instância web que atendeu).
req() {
    local metodo=$1 caminho=$2 corpo=${3:-} headers
    headers=$(mktemp)
    if [[ -n "$corpo" ]]; then
        BODY=$(curl -s -m 20 -D "$headers" -X "$metodo" -H 'Content-Type: application/json' \
            --data-binary "$corpo" -w '\n%{http_code}' "$URL$caminho")
    else
        BODY=$(curl -s -m 20 -D "$headers" -X "$metodo" -w '\n%{http_code}' "$URL$caminho")
    fi
    STATUS=${BODY##*$'\n'}
    BODY=${BODY%$'\n'*}
    SERVIDOR=$(tr -d '\r' < "$headers" | awk -F': ' 'tolower($1)=="x-server-name"{print $2}')
    rm -f "$headers"
}

# Mostra a requisição e a resposta resumida.
mostra_req() {
    printf '  %s %-38s → %s %s%s\n' "$1" "$2" "$STATUS" "${SERVIDOR:+[$SERVIDOR] }" "${3:-}"
}

# Avalia uma expressão Python sobre o JSON de BODY (variável d).
#   json "d['imovel']['id']"
json() {
    python3 -c "import json,sys
d = json.loads(sys.stdin.read() or 'null')
r = $1
print('' if r is None else r)" <<<"$BODY" 2>/dev/null
}

erro_api() { json "d.get('error', '')"; }

novo_id() { echo "IMV-$1-$(date +%H%M%S)"; }

cadastra() { # cadastra ID ENDERECO PROPRIETARIO
    req POST /api/imoveis "{\"id\":\"$1\",\"endereco\":\"$2\",\"proprietario\":\"$3\"}"
}

transfere() { # transfere ID NOVO_PROPRIETARIO
    req POST "/api/imoveis/$1/transferencias" "{\"novoProprietario\":\"$2\"}"
}

# ------------------------------------------------------------------ estado do cluster

# Imprime "nome disponivel altura ultimoHash" de cada nó (via GET /api/nos).
nos() {
    req GET /api/nos
    json "'\n'.join(f\"{n['no']} {'sim' if n['disponivel'] else 'nao'} {n['altura'] if n['altura'] is not None else '-'} {n['ultimoHash'] or '-'}\" for n in d['nos'])"
}

mostra_nos() {
    local linha nome disp alt hash
    while read -r nome disp alt hash; do
        [[ -z "$nome" ]] && continue
        if [[ "$disp" == sim ]]; then
            linha="${VERDE}disponível${FIM}   altura $alt   hash ${hash:0:12}…"
        else
            linha="${VERM}indisponível${FIM}"
        fi
        printf '  %-12s %s\n' "$nome" "$linha"
    done <<<"$(nos)"
}

no_disponivel() { # no_disponivel blockchain2 → 0 se disponível
    nos | awk -v n="$1" '$1==n && $2=="sim"{f=1} END{exit !f}'
}

altura_coordenador() { nos | awk '$1=="blockchain1"{print $3}'; }

# Todos os nós disponíveis com a mesma altura e o mesmo último hash.
nos_sincronizados() {
    nos | awk '$2!="sim"{fora=1} {k[$3" "$4]=1} END{n=0; for(i in k)n++; exit (fora || NR!=3 || n!=1)}'
}

# Contêineres com health check "healthy" no Docker (a JVM terminou de subir).
#   saudaveis blockchain2 blockchain3
saudaveis() {
    local s
    for s in "$@"; do
        [[ "$(docker compose ps --format '{{.Health}}' "$s" 2>/dev/null)" == "healthy" ]] || return 1
    done
}

# Sincronizados em duas leituras seguidas: evita aceitar um instante em que um nó
# recém-iniciado respondeu, mas ainda oscila entre disponível e indisponível.
nos_estaveis() {
    nos_sincronizados && sleep 3 && nos_sincronizados
}

# aguarda "descrição" <condição...>  (repete a condição até TIMEOUT segundos)
aguarda() {
    local desc=$1 inicio=$SECONDS; shift
    printf '  %s⏳ %s%s' "$DIM" "$desc" "$FIM"
    until "$@"; do
        if (( SECONDS - inicio >= TIMEOUT )); then
            printf '\n'
            erro "tempo esgotado (${TIMEOUT}s): $desc"
            return 1
        fi
        printf '.'
        sleep 2
    done
    printf ' %s(%ds)%s\n' "$DIM" $((SECONDS - inicio)) "$FIM"
}

# As duas instâncias web atendendo pelo HAProxy.
web_alternando() {
    local vistos
    vistos=$(for _ in 1 2 3 4; do req GET /api/nos; echo "$SERVIDOR"; done | sort -u | tr -d '\n')
    [[ "$vistos" == "WEB-01WEB-02" ]]
}

no_indisponivel() { ! no_disponivel "$1"; }

# Garante o cluster completo antes de um cenário (útil ao rodar fora de ordem).
garante_cluster_completo() {
    local parados=()
    for s in blockchain1 blockchain2 blockchain3; do
        no_disponivel "$s" || parados+=("$s")
    done
    web_alternando || parados+=(web1 web2)
    if (( ${#parados[@]} > 0 )); then
        passo "Preparação: religando serviços parados (${parados[*]})"
        executa docker compose start "${parados[@]}"
        aguarda "contêineres saudáveis" saudaveis "${parados[@]}"
        aguarda "nós sincronizados e estáveis" nos_estaveis
        aguarda "WEB-01 e WEB-02 atendendo" web_alternando
    fi
}

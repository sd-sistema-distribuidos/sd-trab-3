#!/usr/bin/env bash
# Valida o "docker compose up --build" do zero (Task 14).
#
#   ./scripts/validar-compose.sh           sobe do zero (APAGA os volumes da blockchain)
#   ./scripts/validar-compose.sh --manter  não apaga volumes nem derruba o cluster no início
#
# Ao final o cluster fica no ar em http://localhost:8080.
set -uo pipefail
cd "$(dirname "$0")/.."

URL=http://localhost:8080
FALHAS=0
ok()   { printf '  \e[32m✔\e[0m %s\n' "$1"; }
erro() { printf '  \e[31m✘\e[0m %s\n' "$1"; FALHAS=$((FALHAS + 1)); }
passo(){ printf '\n\e[1m== %s\e[0m\n' "$1"; }
json() { python3 -c "import json,sys; d=json.load(sys.stdin); print($1)"; }

if ! docker info >/dev/null 2>&1; then
    printf '\e[31mSem acesso ao Docker:\e[0m %s\n' "$(docker info 2>&1 | tail -1)"
    echo "Rode com sudo (sudo $0) ou adicione seu usuário ao grupo docker."
    exit 2
fi

if [[ "${1:-}" != "--manter" ]]; then
    passo "Derrubando o cluster e apagando os volumes"
    docker compose down -v --remove-orphans
fi

passo "Build e subida (aguardando health checks)"
if docker compose up --build -d --wait --wait-timeout 180; then
    ok "todos os contêineres saudáveis"
else
    erro "algum contêiner não ficou saudável"
    docker compose ps
fi
docker compose ps --format 'table {{.Name}}\t{{.Status}}'

passo "Volumes independentes por nó"
for i in 1 2 3; do
    v=cluster-blockchain_blockchain$i-data
    docker volume inspect "$v" >/dev/null 2>&1 && ok "$v" || erro "volume $v não existe"
done

passo "Entrada única pelo HAProxy"
sleep 3 # health checks do HAProxy (rise 2 x inter 1s)
[[ "$(curl -s -o /dev/null -w '%{http_code}' $URL/)" == 200 ]] && ok "interface em $URL/" || erro "interface não respondeu"
[[ "$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8404/stats)" == 200 ]] && ok "stats em :8404/stats" || erro "stats não respondeu"

disp=$(curl -s $URL/api/nos | json "d['disponiveis']" 2>/dev/null)
[[ "$disp" == 3 ]] && ok "3 de 3 nós da blockchain disponíveis" || erro "nós disponíveis: ${disp:-?}"

servidores=$(for _ in 1 2 3 4; do curl -s -D - -o /dev/null $URL/api/imoveis | tr -d '\r' | awk -F': ' 'tolower($1)=="x-server-name"{print $2}'; done | sort -u | tr '\n' ' ')
[[ "$servidores" == "WEB-01 WEB-02 " ]] && ok "Round Robin entre $servidores" || erro "alternância esperada WEB-01/WEB-02, obtido: $servidores"

passo "Escrita confirmada e persistência após down/up"
ID="VALIDA-$(date +%s)"
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST $URL/api/imoveis -H 'Content-Type: application/json' \
    -d "{\"id\":\"$ID\",\"endereco\":\"Rua do Teste, 1\",\"proprietario\":\"Validação\"}")
[[ "$code" == 201 ]] && ok "cadastro $ID gravado (201)" || erro "cadastro respondeu $code"

alturas() { curl -s $URL/api/nos | json "' '.join(str(n['altura']) for n in d['nos'])" 2>/dev/null; }
antes=$(alturas)
if docker compose down >/dev/null 2>&1 && docker compose up -d --wait --wait-timeout 180 >/dev/null 2>&1; then
    ok "cluster derrubado e recriado (down + up)"
else
    erro "falha no down/up; a verificação de persistência não vale"
fi
sleep 3
depois=$(alturas)
[[ -n "$antes" && "$antes" == "$depois" ]] && ok "alturas dos nós preservadas: $depois" || erro "alturas antes [$antes] depois [$depois]"
curl -s $URL/api/imoveis | grep -q "\"$ID\"" && ok "imóvel $ID continua cadastrado" || erro "imóvel $ID sumiu após down/up"

valida=$(curl -s $URL/api/blockchain/integridade | json "d['valida']" 2>/dev/null)
[[ "$valida" == True ]] && ok "cadeia íntegra em todos os nós" || erro "integridade: ${valida:-?}"

echo
if (( FALHAS == 0 )); then
    printf '\e[32mTudo certo.\e[0m Cluster no ar em %s\n' "$URL"
else
    printf '\e[31m%d verificação(ões) falharam.\e[0m Logs: docker compose logs <serviço>\n' "$FALHAS"
    exit 1
fi

#!/bin/bash
# ================================================================
# TEST TRAFFIC GENERATOR
# ================================================================
# Run this after starting everything to generate test data.
# Without traffic, there are no metrics or traces to see!
#
# Usage:
#   chmod +x test.sh    (make it executable, one-time only)
#   ./test.sh           (run it)
# ================================================================

BASE="http://localhost:8080"
GREEN="\033[32m"
RED="\033[31m"
YELLOW="\033[33m"
BLUE="\033[34m"
RESET="\033[0m"

echo -e "${BLUE}================================================${RESET}"
echo -e "${BLUE}  OTel Pure — Traffic Generator                ${RESET}"
echo -e "${BLUE}================================================${RESET}"
echo ""

# Check app is up before starting
echo -n "Checking if app is running... "
if curl -sf "$BASE/hello" > /dev/null 2>&1; then
    echo -e "${GREEN}OK!${RESET}"
else
    echo -e "${RED}FAILED${RESET}"
    echo "Make sure Quarkus is running: cd app && mvn quarkus:dev"
    exit 1
fi

echo ""
echo "Sending traffic. Watch metrics appear in Grafana!"
echo -e "Press ${RED}Ctrl+C${NC} to stop."
echo ""

COUNT=0
while true; do
    COUNT=$((COUNT + 1))
    echo -e "${YELLOW}── Round $COUNT ──────────────────────────${RESET}"

    # /hello — counter goes up
    echo -n "  GET /hello        → "
    curl -s "$BASE/hello" | python3 -c "import sys,json; d=json.load(sys.stdin); print(f\"OK ({d['delayMs']}ms)\")" 2>/dev/null || echo "error"

    # /order — counter + histogram + child spans in Jaeger
    echo -n "  POST /order       → "
    curl -s -X POST "$BASE/order" | python3 -c "import sys,json; d=json.load(sys.stdin); print(f\"OK (total={d['totalTimeMs']}ms, db={d['dbTimeMs']}ms, pay={d['paymentTimeMs']}ms)\")" 2>/dev/null || echo "error"

    # /fail — always errors, generates error counter metrics
    echo -n "  GET /fail         → "
    HTTP=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/fail")
    echo -e "${RED}HTTP $HTTP (error — expected!)${RESET}"

    # /users/join — gauge goes up
    echo -n "  GET /users/join   → "
    curl -s "$BASE/users/join" | python3 -c "import sys,json; d=json.load(sys.stdin); print(f\"Active users: {d['activeUsers']}\")" 2>/dev/null || echo "ok"

    # Sometimes users leave — gauge goes down
    if [ $((RANDOM % 2)) -eq 0 ]; then
        echo -n "  GET /users/leave  → "
        curl -s "$BASE/users/leave" | python3 -c "import sys,json; d=json.load(sys.stdin); print(f\"Active users: {d['activeUsers']}\")" 2>/dev/null || echo "ok"
    fi

    echo ""
    sleep 3
done

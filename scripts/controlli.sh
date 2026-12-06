#!/usr/bin/env bash
# Controlli fissi di fine tappa per Spicci. Output corto, pensato per essere letto da un agente.
# Uso (dalla radice del repository, anche in Git Bash su Windows):
#   bash scripts/controlli.sh <commit di inizio tappa>
# Esempio: bash scripts/controlli.sh cac4863
# Non compila e non avvia nulla: build, test e permessi del manifest li verifica la CI.

set -u
BASE="${1:-}"
MAIN=app/src/main/kotlin
FAIL=0
ok()   { echo "OK    $1"; }
warn() { echo "VEDI  $1"; }
bad()  { echo "NO    $1"; FAIL=$((FAIL+1)); }

if [ -z "$BASE" ] || ! git rev-parse --verify -q "$BASE^{commit}" >/dev/null; then
  echo "Uso: bash scripts/controlli.sh <commit di inizio tappa>"; exit 2
fi
echo "Controlli da $(git rev-parse --short "$BASE") a $(git rev-parse --short HEAD)"

# 1. Denaro: mai virgola mobile nel codice dell'app (eccezioni: ChartGeometry.kt, MonthSwipe.kt, MonthTransition.kt, FontScale.kt e AddExpenseTransition.kt, pixel e frazioni di schermo, mai importi)
hits=$(grep -rnE '\b(Double|Float)\b|toDouble\(|toFloat\(' "$MAIN" | grep -vE '\.(dp|sp)\b|alpha|fraction|weight|Offset|animat|domain/calc/ChartGeometry\.kt|ui/components/MonthSwipe\.kt|ui/components/MonthTransition\.kt|ui/components/FontScale\.kt|ui/navigation/AddExpenseTransition\.kt' || true)
[ -z "$hits" ] && ok "nessun Double/Float nel codice dell'app" || { bad "virgola mobile nel codice:"; echo "$hits" | head -5; }

# 2. "Oggi" solo dal Clock iniettato
hits=$(grep -rn 'now()' "$MAIN" | grep -v 'AppContainer.kt' || true)
[ -z "$hits" ] && ok "now() solo in AppContainer" || { bad "now() fuori da AppContainer:"; echo "$hits" | head -5; }

# 3. Schema del database
changed=$(git diff --name-only "$BASE"..HEAD -- app/schemas)
if [ -z "$changed" ]; then ok "schema del database invariato"
else
  warn "schema cambiato: $changed"
  git grep -qE 'Migration\(' HEAD -- "$MAIN" && ok "esiste una Migration nel codice" || bad "schema cambiato senza Migration"
  git grep -qiE 'migration' HEAD -- app/src/test && ok "esiste un test di migrazione" || bad "schema cambiato senza test di migrazione"
fi

# 4. Segreti
hits=$(git ls-files | grep -iE '\.(jks|keystore|p12|pfx)$|pswd|password' || true)
[ -z "$hits" ] && ok "nessun file di chiavi o password nel repository" || { bad "file sospetti tracciati:"; echo "$hits"; }
hits=$(git grep -nE '(storePassword|keyPassword|SPICCI_[A-Z_]+)[[:space:]]*=[[:space:]]*"[^"]+"' HEAD -- . ':!docs' || true)
[ -z "$hits" ] && ok "nessuna password scritta nel codice" || { bad "password nel codice:"; echo "$hits" | head -3; }

# 5. Permessi nel manifest sorgente
tags=$(tr '\n' ' ' < app/src/main/AndroidManifest.xml | grep -oE '<uses-permission[^>]*>' || true)
perm=$(echo "$tags" | grep -v 'tools:node="remove"' | grep . || true)
if echo "$tags" | grep -q 'android.permission.INTERNET' && [ -z "$perm" ]; then ok "manifest: INTERNET rimosso, nessun altro permesso"
else bad "manifest: controllare i permessi"; echo "$perm"; fi

# 6. Colori uguali ai token del design
tok=$(grep -oE '#[0-9a-fA-F]{6}' docs/design/tokens.json | tr -d '#' | tr 'a-f' 'A-F' | sort -u)
kt=$(grep -oE '0x[fF]{2}[0-9a-fA-F]{6}' "$MAIN"/it/pinnella/spicci/ui/theme/Color.kt | cut -c5- | tr 'a-f' 'A-F' | sort -u)
only_kt=$(comm -13 <(echo "$tok") <(echo "$kt")); only_tok=$(comm -23 <(echo "$tok") <(echo "$kt"))
[ -z "$only_kt$only_tok" ] && ok "colori del tema = token del design" || { bad "colori diversi tra Color.kt e tokens.json"; echo "  solo nel codice: $only_kt"; echo "  solo nei token: $only_tok"; }

# 7. Testi nel codice (il lint blocca HardcodedText solo nell'XML)
hits=$(grep -rnE 'Text\(\s*(text\s*=\s*)?"[^"$]*[A-Za-z]{3}' "$MAIN" || true)
[ -z "$hits" ] && ok "nessun testo dell'interfaccia scritto nel codice" || { warn "possibili testi nel codice (verificare):"; echo "$hits" | head -5; }

# 8. Test
n_now=$(git grep -c '@Test' HEAD -- app/src/test | awk -F: '{s+=$NF} END{print s+0}')
n_base=$(git grep -c '@Test' "$BASE" -- app/src/test | awk -F: '{s+=$NF} END{print s+0}')
[ "$n_now" -ge "$n_base" ] && ok "test: $n_base -> $n_now" || bad "test diminuiti: $n_base -> $n_now"

# 9. Versione
echo "INFO  $(grep -E 'versionCode|versionName' app/build.gradle.kts | tr -s ' ' | paste -sd ' ')"

# 10. Lavoro salvato e CI
[ -z "$(git status --porcelain)" ] && ok "nessuna modifica non salvata" || warn "modifiche non salvate in git"
if command -v gh >/dev/null 2>&1; then
  ci=$(gh run list --limit 1 --json conclusion,headSha,displayTitle -q '.[0] | "\(.conclusion) \(.headSha[0:7]) \(.displayTitle)"' 2>/dev/null)
  [ -n "$ci" ] && echo "INFO  ultima CI: $ci" || warn "CI non leggibile con gh"
else warn "gh non disponibile: controllare la CI a mano"; fi

echo "File cambiati: $(git diff --name-only "$BASE"..HEAD | wc -l). I piu' modificati:"
git diff --stat "$BASE"..HEAD -- app/src/main | sort -t'|' -k2 -rn | head -5
[ "$FAIL" -eq 0 ] && echo "ESITO: nessun problema bloccante" || echo "ESITO: $FAIL problemi da guardare"
exit "$FAIL"

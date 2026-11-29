#!/usr/bin/env bash
# Preuzima Neobrutalism komponente sa neobrutalism.dev (shadcn registar) u src/components/ui aplikacije.
#   shared/ui-theme/add-components.sh parking/frontend button card input label badge table alert
# Komponente se komituju, pa build ne zavisi od dostupnosti sajta.
set -euo pipefail
APP="$1"; shift
cd "$(dirname "$0")/../../$APP"
mkdir -p src/components/ui
for name in "$@"; do
  curl -fsS "https://www.neobrutalism.dev/r/$name.json" | python3 -c '
import json, sys, os
item = json.load(sys.stdin)
for f in item["files"]:
    target = f.get("target") or f["path"]
    target = target.replace("components/ui/", "src/components/ui/") if not target.startswith("src/") else target
    os.makedirs(os.path.dirname(target), exist_ok=True)
    open(target, "w").write(f["content"])
    print("  +", target)
'
done

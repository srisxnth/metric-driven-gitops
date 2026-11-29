# shellcheck shell=bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=versions.env
source "$ROOT/scripts/versions.env"
CLUSTER="${CLUSTER:-gitops-lab}"
c_blue=$'\033[34m'; c_green=$'\033[32m'; c_red=$'\033[31m'; c_off=$'\033[0m'
step() { printf '%s▸ %s%s\n' "$c_blue" "$*" "$c_off"; }
ok()   { printf '%s✓ %s%s\n' "$c_green" "$*" "$c_off"; }
die()  { printf '%s✗ %s%s\n' "$c_red" "$*" "$c_off" >&2; exit 1; }
need() { for b in "$@"; do command -v "$b" >/dev/null 2>&1 || die "missing required tool: $b"; done; }
rand() { LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c "${1:-24}"; }

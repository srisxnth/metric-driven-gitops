#!/usr/bin/env bash
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"
need kind
kind delete cluster --name "$CLUSTER"
ok "cluster '$CLUSTER' deleted (.lab-credentials kept)"

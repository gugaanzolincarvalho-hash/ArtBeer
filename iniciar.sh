#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
[ -f GestaoVendas.jar ] || sh compilar.sh
exec java -jar GestaoVendas.jar

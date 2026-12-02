#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
sh dependencias.sh
mkdir -p build
javac -encoding UTF-8 -cp 'lib/*' -d build src/ArtBeer.java src/Pedido.java
jar cfm GestaoVendas.jar MANIFEST.MF -C build .

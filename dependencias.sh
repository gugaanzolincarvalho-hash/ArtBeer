#!/usr/bin/env sh
set -eu
mkdir -p lib
baixar() {
  [ -f "lib/$2" ] && return 0
  curl -fLsS "https://repo.maven.apache.org/maven2/$1" -o "lib/$2.tmp"
  mv "lib/$2.tmp" "lib/$2"
}
baixar org/xerial/sqlite-jdbc/3.50.3.0/sqlite-jdbc-3.50.3.0.jar sqlite-jdbc.jar
baixar com/google/code/gson/gson/2.13.1/gson-2.13.1.jar gson.jar

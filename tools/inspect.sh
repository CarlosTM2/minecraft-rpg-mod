#!/usr/bin/env bash
# Affiche les signatures (javap) des classes listées dans tools/inspect-classes.txt.
# Outil de développement, lancé par le workflow "inspect".
set -u
JARS=$(find "$HOME/.gradle" "$PWD/.gradle" -name "*.jar" 2>/dev/null | grep -v -- "-sources" | grep -E "minecraft|fabric" )
echo "### JARS"; echo "$JARS" | grep -E "minecraft-(merged|common|clientOnly|client|server)|fabric-api|fabric-.*-v[0-9]" | head -80
while read -r cls; do
  [ -z "$cls" ] && continue
  case "$cls" in asset:*)
    f="${cls#asset:}"; echo "################ $cls"
    for j in $JARS; do c=$(unzip -p "$j" "$f" 2>/dev/null | head -c 4000); [ -n "$c" ] && { echo "$c"; echo "(dans $j)"; break; }; done
    continue;; b64:*)
    f="${cls#b64:}"; echo "################ $cls"
    for j in $JARS; do if unzip -l "$j" "$f" >/dev/null 2>&1; then unzip -p "$j" "$f" | base64 -w0; echo; echo "B64END"; break; fi; done
    continue;; list:*)
    f="${cls#list:}"; echo "################ $cls"
    for j in $JARS; do unzip -l "$j" 2>/dev/null | grep -E "$f" | head -40; done
    continue;; esac
  path="${cls//.//}.class"
  found=""
  for j in $JARS; do
    if unzip -l "$j" "$path" >/dev/null 2>&1; then found="$j"; break; fi
  done
  echo "################ $cls  ($found)"
  if [ -n "$found" ]; then javap -p -cp "$found" "$cls" 2>&1 | head -${MAXLINES:-5000}; else echo "NOT FOUND"; fi
done < tools/inspect-classes.txt

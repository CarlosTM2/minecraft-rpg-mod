#!/usr/bin/env bash
# Affiche les signatures (javap) des classes listées dans tools/inspect-classes.txt.
# Outil de développement, lancé par le workflow "inspect".
set -u
JARS=$(find "$HOME/.gradle" "$PWD/.gradle" -name "*.jar" 2>/dev/null | grep -v -- "-sources" | grep -E "minecraft|fabric" )
echo "### JARS"; echo "$JARS" | grep -E "minecraft-(merged|common|clientOnly|client|server)|fabric-api|fabric-.*-v[0-9]" | head -80
while read -r cls; do
  [ -z "$cls" ] && continue
  path="${cls//.//}.class"
  found=""
  for j in $JARS; do
    if unzip -l "$j" "$path" >/dev/null 2>&1; then found="$j"; break; fi
  done
  echo "################ $cls  ($found)"
  if [ -n "$found" ]; then javap -p -cp "$found" "$cls" 2>&1 | head -${MAXLINES:-5000}; else echo "NOT FOUND"; fi
done < tools/inspect-classes.txt

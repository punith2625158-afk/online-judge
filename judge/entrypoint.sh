#!/bin/sh
set -eu
# Two base64 lines: source, then input. No host mounts.
cd /work
IFS= read -r source
IFS= read -r input
printf '%s' "$source" | base64 -d > Main.java
printf '%s' "$input" | base64 -d > stdin.txt
if ! timeout -k 1s 12s javac -J-Xmx96m -J-XX:ActiveProcessorCount=1 -proc:none Main.java >&2; then exit 20; fi
set +e
timeout -k 1s 3s java -XX:ActiveProcessorCount=1 -Xmx64m -Xss256k -cp /work Main < stdin.txt
rc=$?
case "$rc" in
  0) exit 0 ;;
  124|137) exit 21 ;;
  *) exit 22 ;;
esac

#!/bin/bash
set -e
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS
J=${ANDROID_JAR:-$(find /usr/lib/android-sdk -name android.jar | head -1)}
P=$(cd "${PRIVADO:-../../novels}" && pwd)  # pasta privada: chaves e conteúdo
mkdir -p assets; cp "$P/Leitor de Novels.html" assets/leitor.html; cp "$P/conteudo.chave" assets/chave.txt
rm -rf out; mkdir -p out/c
javac -nowarn -source 8 -target 8 -bootclasspath "$J" -d out/c src/br/leitor/novels/*.java 2>&1 | grep -v warning || true
dalvik-exchange --dex --min-sdk-version=23 --output=out/classes.dex out/c
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$J" -0 arsc -F out/a.apk
(cd out && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 out/a.apk out/b.apk
[ -f "$P/app/chave.jks" ] || { echo "Falta a chave de assinatura"; exit 1; }
apksigner sign --ks "$P/app/chave.jks" --ks-pass file:"$P/app/chave.txt" --out "$P/Leitor de Novels 1.2.apk" out/b.apk
apksigner verify --verbose --min-sdk-version 23 "$P/Leitor de Novels 1.2.apk" | head -5
zipalign -c 4 "$P/Leitor de Novels 1.2.apk" && echo alinhado
aapt dump badging "$P/Leitor de Novels 1.2.apk" | grep -E 'package|sdk|target|launch|label:|permission'
unzip -l "$P/Leitor de Novels 1.2.apk"

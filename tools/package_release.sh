#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 ]]; then
    printf 'Uso: %s VERSAO CODIGO DIRETORIO_DE_SAIDA\n' "$0" >&2
    exit 2
fi

version=$1
code=$2
if [[ ! $version =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[A-Za-z0-9.-]+)?$ || ! $code =~ ^[1-9][0-9]{0,9}$ ]]; then
    printf '%s\n' 'Informe uma versão sem prefixo v e um código de versão positivo.' >&2
    exit 2
fi

: "${ANDROID_HOME:?Configure ANDROID_HOME.}"
: "${LEARNUP_KEYSTORE:?Informe o caminho do keystore de distribuição.}"
: "${LEARNUP_PASSWORD_FILE:?Informe o caminho de um arquivo privado com a senha do keystore.}"

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
output=$(realpath -m -- "$3")
keystore=$(realpath -- "$LEARNUP_KEYSTORE")
password_file=$(realpath -- "$LEARNUP_PASSWORD_FILE")
sdk_tools=$(realpath -- "$ANDROID_HOME/build-tools/${ANDROID_BUILD_TOOLS_VERSION:-35.0.0}")
gradle=${LEARNUP_GRADLE:-"$root/gradlew"}
repo=${LEARNUP_RELEASE_REPO:-Hailton-Reis/LearnUp}

if [[ -e $output ]]; then
    printf '%s\n' 'Escolha um diretório de saída novo. Os arquivos de uma versão anterior não serão substituídos.' >&2
    exit 2
fi
if [[ ! -f $keystore || ! -f $password_file ]]; then
    printf '%s\n' 'O keystore e o arquivo de senha existentes são obrigatórios.' >&2
    exit 2
fi

parent=$(dirname -- "$output")
mkdir -p -- "$parent"
stage=$(mktemp -d -- "$parent/.learnup-release.XXXXXXXX")
trap 'rm -rf -- "$stage"' EXIT

cd -- "$root"
"$gradle" --no-daemon assembleRelease lintDebug testDebugUnitTest \
    "-PlearnupVersionName=$version" "-PlearnupVersionCode=$code" \
    "-PlearnupReleaseRepo=$repo" \
    "-PlearnupExtractNativeLibs=${LEARNUP_EXTRACT_NATIVE_LIBS:-false}" \
    "-PlearnupClassicUi=${LEARNUP_CLASSIC_UI:-false}"
apk="$stage/LearnUp-$version.apk"
"$sdk_tools/apksigner" sign --ks "$keystore" --ks-key-alias "${LEARNUP_KEY_ALIAS:-learnup}" \
    --ks-pass "file:$password_file" --v4-signing-enabled false --out "$apk" \
    app/build/outputs/apk/release/app-release-unsigned.apk
"$sdk_tools/apksigner" verify --print-certs "$apk"
"$sdk_tools/zipalign" -c 4 "$apk"
python3 tools/release_manifest.py "$apk" --aapt "$sdk_tools/aapt" > "$stage/manifest.json"

chmod 644 "$apk" "$stage/manifest.json"
chmod 755 "$stage"
mv -T -- "$stage" "$output"
printf 'Pacote local verificado em %s\n' "$output"

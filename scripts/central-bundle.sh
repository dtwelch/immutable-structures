#!/usr/bin/env bash
set +x
set -eu

if [[ $# == 0 && $OSTYPE == darwin* ]]; then
  key=$(osascript -e 'POSIX path of (choose file with prompt "Choose your exported OpenPGP private key")')
elif [[ $# == 1 ]]; then
  key=$1
else
  echo "Usage: $0 /path/to/private-key.asc" >&2
  exit 1
fi

if [[ ! -f $key || ! -r $key ]]; then
  echo "Cannot read the selected key file." >&2
  exit 1
fi
if [[ $key != /* ]]; then
  key="$PWD/$key"
fi
cd "$(dirname "$0")/.."

unset MAVEN_GPG_KEY MAVEN_GPG_KEY_FINGERPRINT
IFS= read -r -s -p "Signing key passphrase (Enter if none): " passphrase
echo
MAVEN_GPG_PASSPHRASE="$passphrase" mvn -Prelease -DskipUpload \
  -Dgpg.signer=bc -Dgpg.useagent=false "-Dgpg.keyFilePath=$key" clean deploy
unset passphrase

bundle=target/central-publishing/central-bundle.zip
if [[ ! -s $bundle ]]; then
  echo "Maven did not produce $bundle." >&2
  exit 1
fi
echo "Ready for manual upload: $bundle"
if [[ $# == 0 ]]; then
  open -R "$bundle"
  open https://central.sonatype.com/publishing/deployments
fi

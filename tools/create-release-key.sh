#!/usr/bin/env bash
# Creates Jooje's release signing key and a keystore.properties that points to it.
#
#   bash tools/create-release-key.sh [path to new keystore]
#
# The keystore goes OUTSIDE the repository (default: ../keys/jooje-release.jks).
# keytool asks for a password and your name; use a strong password and store it in a
# password manager. Back the keystore up somewhere safe: if it is lost, updates signed
# with a new key will not install over the old app.
set -euo pipefail
cd "$(dirname "$0")/.."

# keytool comes with the JDK: use $JAVA_HOME/bin/keytool, else the one on PATH.
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/keytool" -o -x "$JAVA_HOME/bin/keytool.exe" ]; then
  keytool="$JAVA_HOME/bin/keytool"
elif command -v keytool >/dev/null 2>&1; then
  keytool="keytool"
else
  echo "keytool not found. Set JAVA_HOME to a JDK, e.g.:" >&2
  echo "  JAVA_HOME=/path/to/jdk bash tools/create-release-key.sh" >&2
  exit 1
fi

store="${1:-../keys/jooje-release.jks}"
alias="jooje"
if [ -e "$store" ]; then echo "$store already exists; not overwriting it." >&2; exit 1; fi
mkdir -p "$(dirname "$store")"
# Absolute path; on Windows (Git Bash) "pwd -W" gives E:/... which Java understands.
store="$(cd "$(dirname "$store")" && (pwd -W 2>/dev/null || pwd))/$(basename "$store")"

"$keytool" -genkeypair -v -keystore "$store" -alias "$alias" \
  -keyalg RSA -keysize 4096 -validity 10000 -storetype PKCS12

read -r -s -p "Keystore password again (written to keystore.properties): " pass; echo
cat > keystore.properties <<PROPS
# Release signing for Jooje. Not in git (see .gitignore). PKCS12: key and store share the password.
storeFile=$store
storePassword=$pass
keyAlias=$alias
keyPassword=$pass
PROPS
chmod 600 keystore.properties 2>/dev/null || true

echo
echo "Created $store and keystore.properties."
echo "Certificate fingerprint (give the SHA-256 to IzzyOnDroid if asked):"
"$keytool" -list -v -keystore "$store" -alias "$alias" -storepass "$pass" | grep -E 'SHA256:' || true

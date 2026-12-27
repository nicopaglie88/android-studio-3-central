#!/bin/bash
# Lotto 687+688 (E37/A1+A2): verifiche statiche di sicurezza su host.
set -e
cd ~/workspace/evo4-repo
fail(){ echo "FAIL: $1"; exit 1; }
git ls-files | grep -qi "keystore\|\.jks" && fail "keystore ancora tracciato" || true
grep -q "storePassword '" evo4/app/build.gradle && fail "password letterale in build.gradle" || true
grep -q "keyPassword '" evo4/app/build.gradle && fail "key password letterale in build.gradle" || true
grep -q "EVO4_KEYSTORE_PASSWORD" evo4/app/build.gradle || fail "env firma assente"
grep -q "security-crypto" evo4/app/build.gradle || fail "dipendenza security-crypto assente"
grep -q "^\*.keystore" .gitignore || fail ".gitignore non copre i keystore"
test -f evo4/app/src/main/java/it/evoluzione/evo4/data/security/SecurePrefs.kt || fail "SecurePrefs assente"
N=$(grep -rn 'getSharedPreferences("evo4_auth"\|getSharedPreferences("evo4_gemini"' evo4/app/src/main/java --include='*.kt' | grep -v SecurePrefs.kt | wc -l)
[ "$N" = "0" ] || fail "siti auth/gemini non cifrati: $N"
M=$(grep -c "SecurePrefs.encrypted" evo4/app/src/main/java/it/evoluzione/evo4/MainActivity.kt)
[ "$M" -ge "8" ] || fail "siti MainActivity cifrati: $M < 8"
echo SICUREZZA687-688-OK

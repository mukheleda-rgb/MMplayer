# Stable signing and non-destructive migration

## Why an update was rejected

The old package (`com.mmplayer.music`) was signed with the disposable debug
keystore generated on every CI runner. Android correctly refuses to replace an
installed package signed by a different private key. Increasing the version code
alone does not solve a key mismatch. The certificate embedded in the APK is public;
it does not recover its private key. Do not uninstall the old app, clear data, or
disable Android's signature checks.

The migration package `com.mmplayer.music.stable`, labeled **MIRA** (formerly MIRA Stable in 0.2.18), has a
different application ID so the original can remain installed. It has the same
player, library, local MIRA TV streaming and Google Cast features. From the first
stable install onward, keep **this package ID and the exact same key**. Increase
the version code for every subsequently distributed release.

## One-time migration, without deleting the old app

1. Open the original player → Settings → Local backup (النسخ الاحتياطي المحلي).
   Export a local backup to Downloads and check that `MMplayer-backup.json`
   exists and export reports success. Keep this private unencrypted file.
2. Install only an owner-signed **MIRA** APK alongside the original.
   Never install an artifact marked CI-only or unsigned.
3. Grant media access. Open the same backup dialog in the new MIRA package and import
   the saved JSON, including appearance if desired. Inspect the matched/unmatched
   summary and verify both music and video playlists, favorites, last play,
   and video progress. Media must stay on the device for the records to match.
4. Keep the original app. Verify the new player first; no deletion is necessary.
   The launcher name of both packages is now MIRA. Distinguish them using the
   Android App info version; existing 0.2.18 MIRA Stable installs update directly
   to MIRA 0.2.19 on the same package and certificate.

The current portable format transfers matching audio/video playlists, favorites,
play counts/history, recent audio, last audio/Quran references, last audio
position, video resume and a validated allowlist of appearance settings. It does
**not** contain the actual media or imported images/fonts, timestamp bookmarks,
manual Quran/music corrections, equalizer settings or all other preferences.
Keep original media and the old app to preserve anything not transferred. Imported
items merge without replacing existing data; permission and matching files are
required. It is not a byte-for-byte copy of the legacy app's sandbox.

## Owner-controlled key

Recover the exact previous private key if it exists; do not generate a replacement
thinking it will update the prior package. If the legacy key no longer exists,
generate a private key **once** for the new permanent package. Save the encrypted
keystore and credentials securely under the owner's control. Do not put the
keystore, passwords or tokens in Git, artifacts, CI caches, logs or chat.

Example interactive key creation (skip if an existing stable key is available):

```bash
umask 077
keytool -genkeypair -storetype PKCS12 -keystore "$HOME/mmplayer-stable.p12" \
  -alias mmplayer-stable -keyalg RSA -keysize 3072 -validity 10000
```

The existing owner-held permanent MIRA certificate SHA-256 is `4a5f75bf3076b6108cb0453200a7dcc1402a352d97083c9f0eeae56c56915a7d` (public fingerprint). CI pins this identity. Use a strong private passphrase and make a secure encrypted backup. For PKCS12,
the key password is normally the same as the store password. Do not rotate the key
for ordinary upgrades. Losing it means the stable installed package cannot receive
an update under Android's normal signing rules.

### GitHub Actions configuration (trusted main branch only)

Configure these five encrypted **repository Actions secrets** via the owner's
authenticated GitHub settings or authenticated CLI:

| Secret | Value |
|---|---|
| `MMPLAYER_RELEASE_KEYSTORE_B64` | Base64 of the owner-held encrypted keystore bytes |
| `MMPLAYER_RELEASE_STORE_PASSWORD` | Keystore passphrase |
| `MMPLAYER_RELEASE_KEY_ALIAS` | Key alias |
| `MMPLAYER_RELEASE_KEY_PASSWORD` | Private key passphrase |
| `MMPLAYER_RELEASE_CERT_SHA256` | Lowercase SHA-256 of the DER signing certificate |

The fingerprint can be obtained from `keytool -exportcert -keystore ... -alias ... | sha256sum`.
An authenticated owner can use the following Bash workflow (the commands do not
put the secret values on command lines; disable shell tracing):

```bash
set +x
repo=mukheleda-rgb/MMplayer
keystore="$HOME/mmplayer-stable.p12"
read -r -p 'Key alias: ' key_alias
read -r -s -p 'Keystore password: ' store_password; printf '\n'
read -r -s -p 'Key password: ' key_password; printf '\n'
export MMPLAYER_RELEASE_STORE_PASSWORD="$store_password"
cert="$(keytool -exportcert -keystore "$keystore" -storepass:env MMPLAYER_RELEASE_STORE_PASSWORD -alias "$key_alias" | sha256sum | cut -d' ' -f1)"
[[ "$cert" =~ ^[a-f0-9]{64}$ ]] || exit 1
base64 -w0 "$keystore" | gh secret set MMPLAYER_RELEASE_KEYSTORE_B64 -R "$repo"
printf '%s' "$store_password" | gh secret set MMPLAYER_RELEASE_STORE_PASSWORD -R "$repo"
printf '%s' "$key_alias" | gh secret set MMPLAYER_RELEASE_KEY_ALIAS -R "$repo"
printf '%s' "$key_password" | gh secret set MMPLAYER_RELEASE_KEY_PASSWORD -R "$repo"
printf '%s' "$cert" | gh secret set MMPLAYER_RELEASE_CERT_SHA256 -R "$repo"
unset store_password key_password MMPLAYER_RELEASE_STORE_PASSWORD
```

CI rejects partial setup and mismatched public certificate pins, materializes the
private keystore only in runner-temporary storage after all CI standard tests,
removes it after building, and publishes a stable signed APK only after emulator
tests succeed. If a previous verified stable artifact remains available, the
emulator installs it then updates with the new APK using `adb install -r` without
uninstalling, checks increasing version code and unchanged first-install identity.
If no previous stable artifact remains, it exercises a first installation; this
does not imply the incompatible legacy package was successfully updated.

### Local owner signing without repository secrets

Use the non-installable artifact `MMplayer-unsigned-stable-for-owner-signing` from
a successful workflow. It is built with

```bash
gradle -PmmStableSideBySide=true -PmmUnsignedStableArtifact=true :app:assembleRelease
```

Use Android SDK Build Tools `zipalign` and `apksigner`:

```bash
zipalign -p -f 4 app-release-unsigned.apk mmplayer-aligned.apk
apksigner sign --ks "$HOME/mmplayer-stable.p12" --ks-key-alias mmplayer-stable \
  --out MMplayer-stable.apk mmplayer-aligned.apk
apksigner verify --verbose --print-certs MMplayer-stable.apk
aapt dump badging MMplayer-stable.apk | grep '^package:'
```

The final verified package must be `com.mmplayer.music.stable` with the pinned
certificate. Never use an unsigned candidate or disposable CI signature as an
owner install. Locally signed releases must be checked separately for signature,
version code and actual install; the unsigned artifact is not a complete release.

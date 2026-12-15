# Publishing

## F-Droid

`io.github.mhdzli.jooje.yml` is the build recipe for F-Droid. F-Droid builds the app from the
tagged source and signs it with its own key.

1. Tag the release: the tag must match `commit:` in the recipe (`v0.2.0`), and
   `versionName` / `versionCode` must match `app/build.gradle.kts`.
2. Fork <https://gitlab.com/fdroid/fdroiddata>, copy the file to
   `metadata/io.github.mhdzli.jooje.yml`, and open a merge request. Their CI builds it; a
   reviewer checks the build and the licences.
3. Later releases: bump `versionCode` and `versionName`, add
   `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and push a tag
   `v<versionName>`. `UpdateCheckMode: Tags` lets F-Droid pick it up by itself.

The licence is `GPL-3.0-only` because the WHO `anthro` tables are GPL-3.0 only; the
source code itself is GPL-3.0-or-later.

## IzzyOnDroid

IzzyOnDroid ships the APK you build and sign yourself.

1. Once: `bash tools/create-release-key.sh` creates the signing key (outside the
   repository) and `keystore.properties` (ignored by git). Back up the key.
2. Each release: push a tag `v<versionName>`. `.github/workflows/release.yml` runs the
   tests, builds the APK signed with your key and attaches it (with a SHA-256 file) to a
   GitHub release for the tag, using the changelog for `versionCode` as release notes.
   It needs four repository secrets, set once (Settings > Secrets and variables > Actions,
   or with the GitHub CLI from the project folder):

   ```
   base64 -w0 ../keys/jooje-release.jks | gh secret set JOOJE_KEYSTORE_BASE64
   gh secret set JOOJE_KEYSTORE_PASSWORD   # prompts for the value
   gh secret set JOOJE_KEY_PASSWORD        # the same password
   gh secret set JOOJE_KEY_ALIAS --body jooje
   ```

   To build by hand instead: `./gradlew assembleRelease` gives
   `app/build/outputs/apk/release/app-release.apk`.
3. Once: open an inclusion request at <https://codeberg.org/IzzyOnDroid/repodata/issues>
   (the old GitLab tracker is archived), using the app inclusion template.

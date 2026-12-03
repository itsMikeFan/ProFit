# Releasing ProFit

Every merge to `main` runs `.github/workflows/release.yml`, which:

1. Builds the app with `versionCode = <run number>` and `versionName = 0.1.<run number>`.
2. Signs it with the release key from the repository secrets.
3. Publishes a GitHub Release tagged `v0.1.<run number>` with `ProFit-0.1.<run number>.apk` attached.

The app checks the latest release on launch and offers to download and install it.
The updater reads the version code from the last number of the tag, so keep the tag format.

## One-time setup: the signing key

Android only installs an update over an app signed with the **same** key, so create the key once and keep a backup.
If it is lost, the app must be uninstalled (losing local data unless exported) before a new key's build can be installed.

```bash
keytool -genkeypair -v -keystore profit-release.jks -alias profit \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 profit-release.jks > profit-release.jks.b64   # macOS: base64 -i profit-release.jks -o profit-release.jks.b64
```

Add these four secrets under **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Value |
| --- | --- |
| `PROFIT_KEYSTORE_BASE64` | contents of `profit-release.jks.b64` |
| `PROFIT_KEYSTORE_PASSWORD` | the keystore password you typed |
| `PROFIT_KEY_ALIAS` | `profit` |
| `PROFIT_KEY_PASSWORD` | the key password (same as the keystore password if you pressed Enter) |

Then re-run the Release workflow from the Actions tab, or merge any PR.

## Installing on the phone

1. Download the APK from the latest release on the phone and open it.
2. Allow "Install unknown apps" for the browser when asked.
3. Later updates come through the app itself; allow "Install unknown apps" for ProFit the first time.

Debug builds from PR checks install as a separate app (`ProFit` with id `…profit.debug`) and do not update the release app.

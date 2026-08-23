# DiziPal1577 CloudStream

CloudStream 3 extension project for DiziPal1577.

## Build

```bash
gradle DiziPal1577:make
gradle makePluginsJson
```

The `.cs3` file is produced under `DiziPal1577/build/`.

The provider only forwards direct, unprotected `<video src>` / `<source src>` media URLs. It does not decrypt or bypass the site's `ciphertext` / `iv` / `salt` player data.

## GitHub Actions

Push this repository to GitHub and the workflow will build the `.cs3` file and expose it as an Actions artifact.

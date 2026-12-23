# Security policy

## Supported versions

Only the newest version on the `main` branch gets security fixes.

## Report a problem

Please do not open a public issue. Use **Security > Report a vulnerability** on the
[repository page](https://github.com/aliomar139/KDownloader/security). If that button is missing, open
an issue that says only that you have a security report, without details, and you will get a private
way to send it.

Include the Android version, the app version, the steps, and what an attacker could do.

## What the app does to protect you

- The proxy password is encrypted with a key from the Android Keystore. It is left out of settings
  exports.
- When a proxy is set, links and downloads go through it, and online thumbnails are not loaded.
  Engine updates still connect directly.
- The build stops if the bundled yt-dlp file does not match its known checksum. Later versions are
  downloaded by the app from yt-dlp's GitHub releases over HTTPS.

Problems in yt-dlp or FFmpeg belong to those projects, but please tell us too if they affect this app.

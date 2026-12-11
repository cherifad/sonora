# Sonora site

Static site for Sonora, the Android Subsonic client. English at `/`, French at `/fr/`.

- Preview: `python3 -m http.server -d site 8000`, then open <http://localhost:8000>.
- Deploy: GitHub Pages through `.github/workflows/pages.yml`, which publishes this folder on a push to `develop` or `main`. In the repository settings, set **Pages → Build and deployment → Source** to **GitHub Actions**.
- The canonical and `hreflang` URLs assume `https://cherifad.github.io/sonora/` (English root, `/fr/` French). Update them in `index.html` and `fr/index.html` if the repository or domain changes.
- Screenshots come from `docs/screenshots/sonora`. The site serves WebP derivatives in `site/images/`; the social image uses `immersive-home.png`.
- Geist is self-hosted from `site/fonts/geist-latin.woff2` under the SIL Open Font License (`site/fonts/OFL.txt`). The site is GPL-3.0, like the app.

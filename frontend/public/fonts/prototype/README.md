# Prototype fonts

Unmodified WOFF2 files extracted from the user-supplied `앞서가게 프로토타입 (오프라인).html`.

- Pretendard Variable: all 92 supplied Unicode subsets, for Korean/Latin interface text.
- Gowun Batang: three supplied weight-700 Unicode subsets containing `앞서가게`, for the wordmark only.
- `OFL.txt` contains the copyright notices and SIL Open Font License 1.1.
- Original license sources: [Pretendard](https://github.com/orioncactus/pretendard/blob/main/LICENSE), [Gowun Batang](https://github.com/google/fonts/blob/main/ofl/gowunbatang/OFL.txt).
- Reproduce with `node scripts/import-prototype-fonts.mjs <absolute-prototype-html>` from `frontend`. The script parses JSON only; it does not execute or serve the prototype runtime.
- Fonts are served locally and no font CDN request is required. The browser loads only relevant Unicode subsets.

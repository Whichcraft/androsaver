# Photo-location datasets

The binaries in this directory are checked in so builds, tests and the optional
in-app download never fetch mutable third-party datasets during development.
They are **not** bundled in the APK. When the user taps **Photo Location Data**
in Settings, the app downloads `v1/cities.bin` and `v1/countries.bin` from this
path in the repository, verifies each file's size and SHA-256 against the
constants in `PhotoLocationData.kt`, and only then installs both in
app-private storage.

The download URL uses the `master` branch for stable and Play Store builds and
the `dev` branch for dev builds:

`https://raw.githubusercontent.com/Whichcraft/androsaver/<branch>/app/geodata/v1/<file>`

Stable builds can therefore download the data only once these files have
reached `master`, which happens with the stable release that contains the
feature.

The `v1` directory is part of both the repository path and the app's local
storage. When refreshing a dataset, add a new `vN` directory rather than
changing files under an existing version, then update `VERSION`, the SHA-256
checksums and the sizes in `PhotoLocationData.kt`, the snapshot constants in
`generate.py`, and this file.

The unit tests read the files in `v1/` and verify them against the same
constants used by the app. Downloaded data is usable offline; tapping the
installed **Photo Location Data** row in Settings shows the attribution and
source/license links for both datasets.

## Regenerating

`app/geodata/generate.py` generates both binaries deterministically from the
pinned source snapshots below. With no arguments it downloads the sources and
verifies their SHA-256 checksums; use `--cities-zip` and
`--countries-geojson` to generate from local snapshots instead:

```
python3 app/geodata/generate.py \
  --cities-zip /path/to/cities15000.zip \
  --countries-geojson /path/to/ne_110m_admin_0_countries.geojson
```

The script prints the resulting file sizes and checksums. GeoNames publishes a
rolling dump, so the script verifies the downloaded archive against the pinned
checksum and refuses to generate if it changed; keep a local copy of the pinned
`cities15000.zip` to reproduce this exact build.

## `cities.bin`

- Format: gzip-compressed stream of `DataOutputStream` UTF city name,
  double latitude, double longitude, UTF country code, ending with an empty
  UTF city name.
- Source: GeoNames `cities15000.zip` dump (cities with a population over
  15,000 or a capital), snapshot downloaded 2026-12-31
  (source archive SHA-256 `4acc42e5dceb6354b4dcb726a6fff6bd36ffdcddf0397880f495346c6fd529a3`).
- Attribution: [GeoNames](https://www.geonames.org/), licensed under
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- Size: `667556` bytes.
- Generated file SHA-256: `717f9e614ae7e9d855873f3cd19275673bc6b9849d560aa67aa9a3c6655f1872`.

## `countries.bin`

- Format: gzip-compressed stream of `DataOutputStream` country records with
  polygon rings scaled to millionths of a degree.
- Source: Natural Earth `ne_110m_admin_0_countries.geojson`, pinned to
  `nvkelso/natural-earth-vector` tag `v5.1.2`
  (commit `f1890d9f152c896d250a77557a5751a93d494776`; source SHA-256
  `6866c877d39cba9c357620878839b336d569f8c662d3cfab4cb1dbe2d39c977f`).
- Attribution: [Natural Earth](https://www.naturalearthdata.com/), public domain.
- Size: `73867` bytes.
- Generated file SHA-256: `0e5a803d536f2670851aed6e5b53252df8cc813299f9ce4c006a64ac3a83a49d`.

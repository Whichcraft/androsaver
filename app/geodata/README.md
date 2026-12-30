# Vendored photo-location datasets

The binaries in this directory are checked in so builds and CI never download
mutable third-party datasets. `app/geodata.gradle` verifies their SHA-256
checksums and copies them into the generated assets directory.

## `cities.bin`

- Format: gzip-compressed stream of `DataOutputStream` UTF city name,
  double latitude, double longitude, UTF country code.
- Source: GeoNames `cities500.zip` dump, snapshot downloaded 2026-12-22
  (source archive SHA-256 `61bbb724c76d0935411b247538c2282ccb5141b4a42cf534500418e83b78e1f0`).
- Attribution: [GeoNames](https://www.geonames.org/), licensed under
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- Generated file SHA-256: `517b6e1bf7946eb6a014bc42ce4f22c679afcbfdf458fa2791a639413db0f106`.

## `countries.bin`

- Format: gzip-compressed stream of `DataOutputStream` country records with
  polygon rings scaled to millionths of a degree.
- Source: Natural Earth `ne_10m_admin_0_countries.geojson`, pinned to
  `nvkelso/natural-earth-vector` tag `v5.1.2`
  (commit `f1890d9f152c896d250a77557a5751a93d494776`; source SHA-256
  `239eec57ac17f100a11e2536cffc56752c318b50ae765b0918ff7aab4ce8f255`).
- Attribution: [Natural Earth](https://www.naturalearthdata.com/), public domain.
- Generated file SHA-256: `6a24028272d8896bc99204b9ea48880828dcbb2cce6d8c96c7e2ce05d0165435`.

When refreshing either dataset, regenerate both binaries, update the
`expectedChecksums` in `app/geodata.gradle`, and update this file with the new
source snapshot/version and checksums.

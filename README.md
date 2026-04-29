# expo-store-country

> ## ⚠️ Deprecated — renamed to [`expo-iap-utils`](https://github.com/Navipro70/expo-iap-utils)
>
> This package is no longer maintained. It has been renamed and superseded by **[`expo-iap-utils`](https://www.npmjs.com/package/expo-iap-utils)**, which contains the same `getStorefrontCountry()` function plus additional read-only StoreKit / Google Play Billing utilities (e.g. `getCustomerUserIdFromTransactions()`).
>
> ### Migrate
>
> ```sh
> yarn remove expo-store-country
> yarn add expo-iap-utils
> ```
>
> ```diff
> -import { getStorefrontCountry } from 'expo-store-country';
> +import { getStorefrontCountry } from 'expo-iap-utils';
> ```
>
> Then rebuild your native project (`expo prebuild --clean` if you use CNG).
>
> All future development happens in https://github.com/Navipro70/expo-iap-utils.

---

[![npm version](https://img.shields.io/npm/v/expo-store-country.svg)](https://www.npmjs.com/package/expo-store-country)
[![license](https://img.shields.io/npm/l/expo-store-country.svg)](./LICENSE)

An Expo module that reports the user's **store country** — the active App Store
storefront on iOS and the Play Store billing country on Android — as a
lowercase ISO 3166-1 alpha-2 code (e.g. `"us"`, `"de"`, `"jp"`).

Unlike device-locale or IP-based approaches, this is the country tied to the
user's **Apple ID / Google account**, which is the same country used for
pricing, availability of products, and billing.

## Features

- **Real storefront**, not device locale — uses Apple StoreKit 2 and Google
  Play Billing under the hood.
- **Unified output**: always lowercase ISO 3166-1 alpha-2 (`"us"`, not `"USA"`
  or `"US"`).
- **Universal**: works on iOS, Android and Web (web falls back to the browser's
  BCP 47 region code).
- **New Architecture ready** — built on top of `expo-modules-core`.
- **No initialization required** — just call `getStorefrontCountry()`.
- **Memoized** — the first successful lookup is cached for the JS runtime
  lifetime (storefront cannot change without an app restart). Failed lookups
  are not cached, so transient cold-start misses retry on the next call.
- **Zero external JS dependencies**.

## Why

If you run paid acquisition, report LTV by country, localize pricing, or gate
features by region, `navigator.language` / device locale is not reliable —
users can have a French phone with a US Apple ID. The storefront country is
the only source of truth that matches revenue reports from App Store Connect
and Play Console.

## Installation

```sh
npx expo install expo-store-country
```

Then rebuild your native project:

```sh
npx expo prebuild --clean   # if you use CNG
# or manually:
npx pod-install             # iOS
```

### Requirements

| Platform | Minimum |
| --- | --- |
| iOS | 15.1 (StoreKit 2 `Storefront.current`) |
| Android | API 21 + Google Play Services |
| Web | Any modern browser with `Intl.Locale` |

## Usage

```ts
import { getStorefrontCountry } from 'expo-store-country';

const country = await getStorefrontCountry();
// → "us" | "de" | "jp" | … | null
```

### Example: send the user's country to your backend

```ts
import { getStorefrontCountry } from 'expo-store-country';

export async function registerUser(userId: string) {
  const country = await getStorefrontCountry();
  await api.post('/users', { id: userId, country });
}
```

### Example: gate a feature by region

```ts
import { getStorefrontCountry } from 'expo-store-country';

const EU = new Set([
  'at', 'be', 'bg', 'cy', 'cz', 'de', 'dk', 'ee', 'es', 'fi',
  'fr', 'gr', 'hr', 'hu', 'ie', 'it', 'lt', 'lu', 'lv', 'mt',
  'nl', 'pl', 'pt', 'ro', 'se', 'si', 'sk',
]);

export async function isEuUser() {
  const country = await getStorefrontCountry();
  return country !== null && EU.has(country);
}
```

## API

### `getStorefrontCountry(): Promise<string | null>`

Resolves to the lowercase ISO 3166-1 alpha-2 country code of the active
storefront, or `null` if it cannot be determined.

The first successful call is cached for the JS runtime lifetime. A `null`
result is never cached — subsequent calls will retry. This is useful on
cold start when StoreKit / BillingClient may not have resolved yet.

## How it works

### iOS

Uses StoreKit 2:

```swift
await Storefront.current?.countryCode
```

`Storefront.current` is an async property; it suspends until StoreKit
resolves the active App Store account. No `SKPaymentTransactionObserver`,
`initConnection`, or other setup is required — the getter is self-sufficient.

StoreKit 2 returns ISO 3166-1 **alpha-3** (e.g. `"USA"`), which the JS layer
normalizes to alpha-2 via a built-in 249-entry mapping.

### Android

Spins up a short-lived `BillingClient`, calls `getBillingConfigAsync`, and
tears the connection back down:

```kotlin
BillingClient.newBuilder(context)
  .setListener { _, _ -> }
  .enablePendingPurchases(
    PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
  )
  .build()
  .startConnection(…)        // then
  .getBillingConfigAsync(…)  // returns BillingConfig.countryCode
```

`BillingConfig.countryCode` is already ISO 3166-1 alpha-2. It returns `null`
on devices without Google Play Services or when Play Services is unreachable.

This does **not** conflict with any other `BillingClient` your app may be
using (e.g. from an in-app-purchase SDK) — each instance is independent
and our connection is closed immediately after the call.

### Web

Reads `navigator.languages` (or falls back to `navigator.language`) and
extracts the region via `Intl.Locale(tag).region`. The result is passed
through the same normalization pipeline as native platforms.

## Contract

- Output is guaranteed to be either:
  - A two-character, lowercase, ASCII string matching `^[a-z]{2}$`, or
  - `null`.
- There is no `undefined`, no uppercase, no whitespace, no longer strings.
- Unknown ISO codes (for example, if Apple adds a new region not in the
  lookup table) resolve to `null` rather than leaking a raw alpha-3.

## Comparison to other approaches

| Source | Format | Accuracy | Notes |
| --- | --- | --- | --- |
| `expo-localization` `regionCode` | alpha-2 | Device **region setting**, not store | Fast, but diverges from the user's store account |
| `react-native-iap` `getStorefront()` | alpha-3 / alpha-2 | Real storefront | Requires initializing the IAP module |
| `AdaptyPaywallProduct.regionCode` | alpha-2 | Real storefront | Requires loading a paywall first |
| `expo-store-country` (this) | alpha-2 (normalized) | Real storefront | No setup, memoized, universal |

## License

MIT © Dmitry Matatov

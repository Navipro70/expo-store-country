import ExpoModulesCore
import StoreKit

public class StoreCountryModule: Module {
  public func definition() -> ModuleDefinition {
    Name("StoreCountry")

    // StoreKit 2 Storefront.current (iOS 15+). Returns ISO 3166-1 alpha-3
    // (e.g. "USA"); JS normalizes to alpha-2. No initialization required:
    // StoreKit resolves the storefront against the active App Store account
    // and the async getter suspends until it's ready.
    AsyncFunction("getStorefrontCountry") { () async -> String? in
      await Storefront.current?.countryCode
    }
  }
}

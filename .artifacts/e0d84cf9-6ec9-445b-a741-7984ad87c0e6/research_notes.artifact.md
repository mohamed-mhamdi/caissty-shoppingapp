# KSP Error: KSTypeArgument.type should not have been null (STAR null)

## Findings
- **Error:** `[ksp] java.lang.IllegalStateException: KSTypeArgument.type should not have been null, please file a bug. STAR null`
- **Context:** Occurs during `:app:kspDebugKotlin`.
- **Cause:** Known KSP2 engine bug related to star projections (`<*>`) being handled by older versions of `XProcessing` (used by Dagger/Hilt and Room).
- **Current Versions:**
    - Kotlin: `2.2.10`
    - KSP Plugin: `2.3.10`
    - Hilt: `2.51.1`
    - Room: `2.8.4`

## Potential Solutions
1. **Update Hilt:** Version `2.51.1` is known to have issues with KSP2. Updating to `2.56.2+` (latest `2.60.1`) is the primary recommendation.
2. **Align KSP and Kotlin Versions:** KSP `2.3.10` is likely meant for Kotlin `2.3.10`. Since the project uses Kotlin `2.2.10`, this mismatch could be triggering internal KSP errors.
3. **Disable KSP2:** As a temporary workaround, `ksp.useKSP2=false` in `gradle.properties` can be used, but updating libraries is preferred.

## Next Steps
- Verify Kotlin and KSP version compatibility.
- Update Hilt to `2.60.1`.
- Update Kotlin and KSP to a matched pair (e.g., Kotlin `2.1.0` and KSP `2.1.0-1.0.29` if available, or whatever is stable in this environment).
- Test the build.

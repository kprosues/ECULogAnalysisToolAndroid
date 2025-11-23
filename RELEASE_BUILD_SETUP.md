# Production Release Build Setup

This guide will help you set up signing for production builds.

## Step 1: Create a Keystore

Generate a keystore file using the Java keytool:

```bash
keytool -genkey -v -keystore app/release.keystore -alias release-key -keyalg RSA -keysize 2048 -validity 10000
```

You'll be prompted to enter:
- A password for the keystore (remember this!)
- Your name and organization details
- A password for the key alias (can be the same as keystore password)

**Important:** Keep your keystore file and passwords safe! You'll need them for all future updates to your app.

## Step 2: Configure Signing

1. Copy the example properties file:
   ```bash
   cp keystore.properties.example keystore.properties
   ```

2. Edit `keystore.properties` and fill in your actual values:
   ```properties
   storeFile=app/release.keystore
   storePassword=your-actual-store-password
   keyAlias=release-key
   keyPassword=your-actual-key-password
   ```

3. **Important:** The `keystore.properties` file is already in `.gitignore` and will NOT be committed to version control.

## Step 3: Build Production Release

### Build Release APK:
```bash
./gradlew assembleRelease
```

The signed APK will be at: `app/build/outputs/apk/release/app-release.apk`

### Build Android App Bundle (for Google Play):
```bash
./gradlew bundleRelease
```

The signed AAB will be at: `app/build/outputs/bundle/release/app-release.aab`

## Notes

- **Minification is enabled** for release builds to reduce APK size
- **Resource shrinking is enabled** to remove unused resources
- If `keystore.properties` doesn't exist, the build will still work but the APK will be unsigned (not suitable for distribution)
- The keystore file (`app/release.keystore`) should also be kept secure and backed up

## Troubleshooting

If you get signing errors:
1. Verify `keystore.properties` exists and has correct paths
2. Check that the keystore file path is correct (relative to project root)
3. Ensure passwords are correct
4. Verify the key alias matches what's in the keystore


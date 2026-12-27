# WARGO DRIVE

Android app prototype, version 0.1.

## Build APK with GitHub Actions

1. Upload the contents of this repository to your GitHub repository (keep the `.github/workflows/build-apk.yml` path).
2. Open the **Actions** tab.
3. Select **Build WARGO DRIVE APK**.
4. Press **Run workflow** and wait for the job to finish successfully.
5. Open the completed workflow run and download the artifact **WARGO-DRIVE-0.1-debug-apk**.
6. Unzip the downloaded artifact. The APK inside is `app-debug.apk`.

The workflow uses Java 17, Gradle 8.9, Android SDK Platform 35, and Build Tools 35.0.0.

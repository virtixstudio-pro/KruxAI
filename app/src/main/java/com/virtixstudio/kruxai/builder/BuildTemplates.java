package com.virtixstudio.kruxai.builder;

import java.util.LinkedHashMap;
import java.util.Map;

/** Fichiers de build fournis par KRUX (jamais par l'IA), générés à partir de BuildSpec. */
public final class BuildTemplates {

    private BuildTemplates() { }

    /**
     * Identifiant d'installation unique par application (com.krux.&lt;nom&gt;&lt;6 hexadécimaux&gt;), pour que deux apps
     * créées par KRUX puissent coexister sur le téléphone. Le namespace interne du code reste BuildSpec.NAMESPACE.
     */
    public static String uniqueAppId(String name) {
        String slug = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (slug.length() > 16) slug = slug.substring(0, 16);
        if (slug.isEmpty() || !Character.isLetter(slug.charAt(0))) slug = "app" + slug;
        return "com.krux." + slug + String.format(java.util.Locale.ROOT, "%06x", new java.util.Random().nextInt(0x1000000));
    }

    public static Map<String, String> gradleFiles(BuildSpec s) {
        return gradleFiles(s, BuildSpec.NAMESPACE);
    }

    public static Map<String, String> gradleFiles(BuildSpec s, String applicationId) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("settings.gradle",
            "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n"
            + "dependencyResolutionManagement { repositories { google(); mavenCentral() } }\n"
            + "rootProject.name = \"GeneratedApp\"\ninclude ':app'\n");
        m.put("build.gradle",
            "plugins { id 'com.android.application' version '" + s.agp + "' apply false }\n");
        m.put("gradle.properties",
            "org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n");
        m.put("app/build.gradle",
            "plugins { id 'com.android.application' }\n"
            + "android {\n namespace '" + BuildSpec.NAMESPACE + "'\n compileSdk " + s.compileSdk + "\n"
            + " defaultConfig { applicationId '" + applicationId + "'; minSdk " + s.minSdk
            + "; targetSdk " + s.targetSdk + "; versionCode 1; versionName '1.0' }\n"
            + " compileOptions { sourceCompatibility JavaVersion.VERSION_" + s.jdk
            + "; targetCompatibility JavaVersion.VERSION_" + s.jdk + " }\n}\n"
            + "dependencies {\n implementation 'androidx.appcompat:appcompat:" + s.appcompat + "'\n"
            + " implementation 'com.google.android.material:material:" + s.material + "'\n"
            + " implementation 'androidx.recyclerview:recyclerview:" + s.recyclerview + "'\n"
            + " implementation 'androidx.constraintlayout:constraintlayout:" + s.constraintlayout + "'\n}\n");
        return m;
    }

    /** Étape qui prépare le SDK Android sur le runner GitHub (licences + plateforme + build tools). */
    public static String sdkStep(BuildSpec s) {
        return "      - name: Prepare Android SDK\n"
            + "        run: |\n"
            + "          SDKM=\"${ANDROID_HOME:-$ANDROID_SDK_ROOT}/cmdline-tools/latest/bin/sdkmanager\"\n"
            + "          if [ -x \"$SDKM\" ]; then\n"
            + "            yes | \"$SDKM\" --licenses > /dev/null || true\n"
            + "            \"$SDKM\" \"platforms;android-" + s.compileSdk + "\" \"build-tools;" + s.buildTools + "\" > /dev/null || true\n"
            + "          fi\n";
    }

    /** Clé debug fixe pour toutes les apps générées : une modification s'installe par-dessus l'ancienne. */
    private static final String DEBUG_KEY_B64 = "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";

    public static String signStep() {
        return "      - name: Restore stable debug key\n        run: |\n"
            + "          mkdir -p ~/.android\n"
            + "          echo \"" + DEBUG_KEY_B64 + "\" | base64 -d > ~/.android/debug.keystore\n";
    }

    public static String workflow(BuildSpec s) {
        return "name: Build APK\n"
            + "on:\n  workflow_dispatch:\n"
            + "permissions:\n  contents: read\n"
            + "concurrency:\n  group: build-${{ github.ref }}\n  cancel-in-progress: true\n"
            + "jobs:\n  build:\n    runs-on: ubuntu-latest\n    timeout-minutes: 25\n    steps:\n"
            + "      - uses: actions/checkout@v4\n"
            + "      - uses: actions/setup-java@v4\n        with:\n          distribution: temurin\n          java-version: " + s.jdk + "\n"
            + sdkStep(s)
            + "      - uses: gradle/actions/setup-gradle@v4\n        with:\n          gradle-version: " + s.gradle + "\n"
            + signStep()
            + "      - run: gradle assembleDebug --no-daemon --console=plain\n"
            + "      - uses: actions/upload-artifact@v4\n        with:\n          name: app-debug\n"
            + "          path: app/build/outputs/apk/debug/app-debug.apk\n"
            + "          if-no-files-found: error\n"
            + "          retention-days: 1\n";
    }
}

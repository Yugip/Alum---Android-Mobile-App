plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.android") version "2.2.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20" apply false
}

// OneDrive locks files while syncing them, which makes builds fail with "Access denied" or
// "Unable to delete". When the project is inside OneDrive, build in the user's home folder instead.
if ("OneDrive" in rootDir.path) {
    allprojects {
        val output = File(System.getProperty("user.home"), ".alum-build/$name")
        layout.buildDirectory.set(output)
    }
}
